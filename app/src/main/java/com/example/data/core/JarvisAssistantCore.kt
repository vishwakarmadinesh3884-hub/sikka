package com.example.data.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.ai.JarvisAiRepository
import com.example.data.local.JarvisDatabase
import com.example.data.local.LocalChatCacheRepository
import com.example.data.preferences.JarvisPreferencesRepository
import com.example.data.preferences.JarvisSettings
import com.example.data.system.DeviceControlManager
import com.example.data.system.JarvisAccessibilityService
import com.example.data.voice.VoiceEngine
import com.example.model.ActionResult
import com.example.model.ChatMessage
import com.example.model.DeviceActionType
import com.example.model.DeviceTelemetry
import com.example.model.FutureFocusArea
import com.example.model.FuturePredictionReport
import com.example.model.Hologram3DMode
import com.example.model.HudColorTheme
import com.example.model.JarvisAiModelTier
import com.example.model.JarvisCommandStep
import com.example.model.JarvisPersona
import com.example.model.JarvisStatus
import com.example.model.SuperRoutine
import com.example.model.VoiceLanguage
import com.example.model.VoiceProfile
import com.example.model.ZodiacSign
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "JarvisAssistantCore"

data class JarvisUiState(
    val status: JarvisStatus = JarvisStatus.STANDBY,
    val messages: List<ChatMessage> = emptyList(),
    val streamingReply: String = "",
    val partialTranscript: String = "",
    val rmsLevel: Float = 0f,
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val settings: JarvisSettings = JarvisSettings(),
    val errorNotice: String? = null,
    val showAccessibilityPrompt: Boolean = false,
    val isGeneratingFuture: Boolean = false,
    val futureError: String? = null,
    val latestFutureReport: FuturePredictionReport? = null
)

class JarvisAssistantCore private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val voiceEngine = VoiceEngine(appContext)
    private val deviceControlManager = DeviceControlManager(appContext)
    private val aiRepository = JarvisAiRepository()
    private val prefsRepository = JarvisPreferencesRepository(appContext)
    private val chatCache = LocalChatCacheRepository(
        JarvisDatabase.getInstance(appContext).chatMessageDao()
    )

    private val _uiState = MutableStateFlow(
        JarvisUiState(telemetry = deviceControlManager.readTelemetry())
    )
    val uiState: StateFlow<JarvisUiState> = _uiState.asStateFlow()

    private val _voiceDialogFallbackTrigger = MutableSharedFlow<VoiceLanguage>(extraBufferCapacity = 4)
    val voiceDialogFallbackTrigger: SharedFlow<VoiceLanguage> = _voiceDialogFallbackTrigger.asSharedFlow()

    private val sessionHistory = mutableListOf<Content>()
    private val recentContextTurns = ArrayDeque<String>()
    private var isProcessingAi = false
    private var consecutiveSilentTurns = 0
    private var dialogFallbackTriggeredThisTap = false

    init {
        observeEngines()
    }

    private fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun observeEngines() {
        scope.launch {
            val voiceStateFlow = combine(
                voiceEngine.isListening,
                voiceEngine.isSpeaking,
                voiceEngine.rmsLevel,
                voiceEngine.partialTranscript
            ) { listening, speaking, rms, partial ->
                Triple(listening, speaking, rms to partial)
            }
            val hardwareTriggerFlow = combine(
                deviceControlManager.torchEnabled,
                JarvisAccessibilityService.isConnected
            ) { torchOn, accConnected ->
                torchOn to accConnected
            }
            combine(voiceStateFlow, hardwareTriggerFlow) { voice, _ ->
                val (listening, speaking, rmsPartial) = voice
                val telemetry = deviceControlManager.readTelemetry()
                val computedStatus = when {
                    listening -> JarvisStatus.LISTENING
                    isProcessingAi -> JarvisStatus.THINKING
                    speaking -> JarvisStatus.SPEAKING
                    else -> JarvisStatus.STANDBY
                }
                Triple(computedStatus, rmsPartial, telemetry)
            }.collect { (computedStatus, voicePair, telemetry) ->
                _uiState.update { state ->
                    state.copy(
                        status = computedStatus,
                        rmsLevel = voicePair.first,
                        partialTranscript = voicePair.second,
                        telemetry = telemetry,
                        showAccessibilityPrompt = if (telemetry.accessibilityEnabled) false else state.showAccessibilityPrompt
                    )
                }
            }
        }

        scope.launch {
            prefsRepository.settingsFlow.collect { settings ->
                voiceEngine.updateVoiceTuning(
                    profile = settings.voiceProfile,
                    customPitch = settings.customPitch,
                    customSpeed = settings.customSpeed
                )
                _uiState.update { it.copy(settings = settings) }
            }
        }

        scope.launch {
            chatCache.messagesFlow.collect { cachedMessages ->
                _uiState.update { it.copy(messages = cachedMessages) }
            }
        }

        scope.launch {
            voiceEngine.spokenResults.collect { transcript ->
                consecutiveSilentTurns = 0
                submitQuery(transcript)
            }
        }

        scope.launch {
            voiceEngine.speechErrors.collect { err ->
                val liveTalk = _uiState.value.settings.liveTalkEnabled
                if (err.isPermissionError) {
                    if (liveTalk) {
                        prefsRepository.setLiveTalkEnabled(false)
                    }
                    _uiState.update {
                        it.copy(errorNotice = "Mic permission required — tap Enable Mic or type below.")
                    }
                    return@collect
                }
                if (err.shouldTriggerDialogFallback && !dialogFallbackTriggeredThisTap && !liveTalk) {
                    dialogFallbackTriggeredThisTap = true
                    _uiState.update { it.copy(errorNotice = err.message) }
                    _voiceDialogFallbackTrigger.tryEmit(_uiState.value.settings.voiceLanguage)
                    return@collect
                }
                if (err.shouldTriggerDialogFallback && liveTalk) {
                    // Inline recognizer failed while Live Talk was armed — pause Live Talk instead of popping dialogs
                    prefsRepository.setLiveTalkEnabled(false)
                    _uiState.update {
                        it.copy(errorNotice = "Live Talk paused (inline voice engine unavailable). Tap Mic or type below.")
                    }
                    return@collect
                }
                if (liveTalk && err.isSilenceOrTimeout && hasMicPermission()) {
                    consecutiveSilentTurns++
                    if (consecutiveSilentTurns <= 1 && !isProcessingAi) {
                        delay(450)
                        if (_uiState.value.settings.liveTalkEnabled && !isProcessingAi && hasMicPermission()) {
                            voiceEngine.startListening(
                                language = _uiState.value.settings.voiceLanguage,
                                allowDialogFallback = false
                            )
                            return@collect
                        }
                    }
                    prefsRepository.setLiveTalkEnabled(false)
                    _uiState.update { it.copy(errorNotice = "Live Talk paused (no speech detected).") }
                } else if (!err.isSilenceOrTimeout) {
                    _uiState.update { it.copy(errorNotice = err.message) }
                } else {
                    _uiState.update { it.copy(errorNotice = err.message) }
                }
            }
        }

        scope.launch {
            voiceEngine.speechCompleted.collect {
                val settings = _uiState.value.settings
                if (settings.liveTalkEnabled &&
                    hasMicPermission() &&
                    !isProcessingAi &&
                    !voiceEngine.isListening.value
                ) {
                    delay(280)
                    if (_uiState.value.settings.liveTalkEnabled &&
                        hasMicPermission() &&
                        !isProcessingAi
                    ) {
                        voiceEngine.startListening(
                            language = _uiState.value.settings.voiceLanguage,
                            allowDialogFallback = false
                        )
                    }
                }
            }
        }
    }

    fun refreshTelemetry() {
        _uiState.update { it.copy(telemetry = deviceControlManager.readTelemetry()) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorNotice = null) }
    }

    fun clearFutureError() {
        _uiState.update { it.copy(futureError = null) }
    }

    fun dismissAccessibilityPrompt() {
        _uiState.update { it.copy(showAccessibilityPrompt = false) }
    }

    fun openAccessibilitySettings() {
        deviceControlManager.openAccessibilitySettings()
    }

    fun toggleVoiceFromOrb() {
        when (_uiState.value.status) {
            JarvisStatus.LISTENING -> stopVoiceCapture()
            JarvisStatus.SPEAKING -> stopSpeaking()
            JarvisStatus.THINKING -> Unit
            JarvisStatus.STANDBY -> startVoiceCapture()
        }
    }

    fun startVoiceCapture() {
        if (!hasMicPermission()) {
            scope.launch { prefsRepository.setLiveTalkEnabled(false) }
            _uiState.update {
                it.copy(errorNotice = "Microphone permission needed for voice commands, or type below.")
            }
            return
        }
        consecutiveSilentTurns = 0
        dialogFallbackTriggeredThisTap = false
        _uiState.update { it.copy(errorNotice = null) }
        voiceEngine.startListening(
            language = _uiState.value.settings.voiceLanguage,
            allowDialogFallback = true
        )
    }

    fun onVoiceDialogCancelled() {
        dialogFallbackTriggeredThisTap = true
        voiceEngine.stopListening()
        if (_uiState.value.settings.liveTalkEnabled) {
            scope.launch { prefsRepository.setLiveTalkEnabled(false) }
        }
        _uiState.update { it.copy(errorNotice = null) }
    }

    fun stopVoiceCapture() {
        voiceEngine.stopListening()
    }

    fun stopSpeaking() {
        voiceEngine.stopSpeaking(notifyCompletion = false)
    }

    fun speakText(text: String) {
        voiceEngine.speak(text, _uiState.value.settings.voiceLanguage)
    }

    fun copyToClipboard(text: String): Boolean = deviceControlManager.copyToClipboard(text)

    fun shareText(text: String) {
        deviceControlManager.executeAction(DeviceActionType.SHARE_TEXT, text, text)
    }

    fun setVoiceLanguage(language: VoiceLanguage) {
        scope.launch {
            prefsRepository.setVoiceLanguage(language)
        }
    }

    fun setAiModelTier(tier: JarvisAiModelTier) {
        scope.launch {
            prefsRepository.setAiModelTier(tier)
        }
    }

    fun setPersona(persona: JarvisPersona) {
        scope.launch {
            prefsRepository.setPersona(persona)
        }
    }

    fun setVoiceProfile(profile: VoiceProfile, speakPreview: Boolean = true) {
        val current = _uiState.value.settings
        voiceEngine.updateVoiceTuning(profile, current.customPitch, current.customSpeed)
        scope.launch {
            prefsRepository.setVoiceProfile(profile)
        }
        if (speakPreview) {
            previewVoiceChanger(profile)
        }
    }

    fun setCustomVoiceTuning(pitch: Float, speed: Float, speakPreview: Boolean = false) {
        voiceEngine.updateVoiceTuning(VoiceProfile.CUSTOM, pitch, speed)
        scope.launch {
            prefsRepository.setCustomVoiceTuning(pitch, speed)
        }
        if (speakPreview) {
            previewVoiceChanger(VoiceProfile.CUSTOM)
        }
    }

    fun previewVoiceChanger(profile: VoiceProfile = _uiState.value.settings.voiceProfile) {
        val settings = _uiState.value.settings
        voiceEngine.updateVoiceTuning(profile, settings.customPitch, settings.customSpeed)
        val sample = when (settings.voiceLanguage) {
            VoiceLanguage.HINDI -> "नमस्ते सर! अब मैं ${profile.displayName} आवाज़ में बोल रहा हूँ।"
            VoiceLanguage.HINGLISH -> "Hello Sir! Ab main ${profile.displayName} voice mode me bol raha hoon!"
            VoiceLanguage.ENGLISH -> "Hello Sir! Voice changer switched to ${profile.displayName} mode."
        }
        voiceEngine.speak(sample, settings.voiceLanguage)
    }

    fun setHologramMode(mode: Hologram3DMode) {
        scope.launch {
            prefsRepository.setHologramMode(mode)
        }
    }

    fun setHudTheme(theme: HudColorTheme) {
        scope.launch {
            prefsRepository.setHudTheme(theme)
        }
    }

    fun setAutoSpeakReads(enabled: Boolean) {
        scope.launch {
            prefsRepository.setAutoSpeakReads(enabled)
        }
    }

    fun readAndSpeakCustomText(rawText: String) {
        val textToRead = rawText.trim()
        if (textToRead.isEmpty()) return
        val settings = _uiState.value.settings
        scope.launch {
            chatCache.saveMessage(
                ChatMessage(
                    isUser = false,
                    text = textToRead,
                    actionBadge = "READ ALOUD • ${settings.voiceProfile.shortBadge}"
                )
            )
            voiceEngine.speak(textToRead, settings.voiceLanguage)
        }
    }

    fun toggleTtsEnabled() {
        val next = !_uiState.value.settings.ttsEnabled
        if (!next) {
            voiceEngine.stopSpeaking(notifyCompletion = false)
            scope.launch {
                prefsRepository.setLiveTalkEnabled(false)
            }
        }
        scope.launch {
            prefsRepository.setTtsEnabled(next)
        }
    }

    fun setLiveTalkEnabled(enabled: Boolean) {
        if (enabled && !hasMicPermission()) {
            scope.launch {
                prefsRepository.setLiveTalkEnabled(false)
            }
            _uiState.update {
                it.copy(errorNotice = "Grant microphone access first to arm Live Talk.")
            }
            return
        }
        consecutiveSilentTurns = 0
        dialogFallbackTriggeredThisTap = true
        scope.launch {
            prefsRepository.setLiveTalkEnabled(enabled)
        }
        if (enabled) {
            if (!voiceEngine.isListening.value && !isProcessingAi && !voiceEngine.isSpeaking.value) {
                voiceEngine.startListening(
                    language = _uiState.value.settings.voiceLanguage,
                    allowDialogFallback = false
                )
            }
        } else {
            voiceEngine.stopListening()
        }
    }

    fun setFloatingOrbEnabled(enabled: Boolean) {
        scope.launch {
            prefsRepository.setFloatingOrbEnabled(enabled)
        }
    }

    fun updateWakeGreeting(greeting: String) {
        if (greeting.isBlank()) return
        scope.launch {
            prefsRepository.setWakeGreeting(greeting)
        }
    }

    fun clearConversation() {
        sessionHistory.clear()
        recentContextTurns.clear()
        voiceEngine.stopSpeaking(notifyCompletion = false)
        scope.launch {
            chatCache.clearAll()
        }
    }

    fun readActiveScreenNow() {
        submitQuery("मेरे स्क्रीन पर क्या लिखा है? पढ़कर बताओ।")
    }

    fun runSuperRoutine(routine: SuperRoutine) {
        submitQuery(routine.commandPrompt)
    }

    fun testDirectAction(action: DeviceActionType, sampleCommand: String, parameter: String? = null) {
        if (action == DeviceActionType.NONE ||
            action == DeviceActionType.READ_SCREEN ||
            action == DeviceActionType.READ_CLIPBOARD
        ) {
            submitQuery(sampleCommand)
            return
        }
        scope.launch {
            chatCache.saveMessage(ChatMessage(isUser = true, text = sampleCommand))
            executeCommandSteps(
                steps = listOf(JarvisCommandStep(action, parameter)),
                rawQuery = sampleCommand,
                aiHumanReply = "",
                settings = _uiState.value.settings
            )
        }
    }

    fun analyzePhotoWithVision(bitmap: Bitmap, question: String) {
        if (isProcessingAi) {
            _uiState.update {
                it.copy(errorNotice = "J.A.R.V.I.S. is processing the current directive, please wait a moment.")
            }
            return
        }
        val prompt = question.trim().ifBlank {
            when (_uiState.value.settings.voiceLanguage) {
                VoiceLanguage.HINDI -> "इस फोटो में क्या दिख रहा है? विस्तार से समझाओ।"
                VoiceLanguage.HINGLISH -> "Is photo me kya hai? Mujhe detail aur simple language me samjhao."
                VoiceLanguage.ENGLISH -> "Describe and analyze everything important in this image."
            }
        }

        voiceEngine.stopSpeaking(notifyCompletion = false)
        _uiState.update { it.copy(errorNotice = null, streamingReply = "") }

        scope.launch {
            val settings = _uiState.value.settings
            chatCache.saveMessage(
                ChatMessage(
                    isUser = true,
                    text = prompt,
                    actionBadge = "VISION PHOTO"
                )
            )
            isProcessingAi = true
            _uiState.update { it.copy(status = JarvisStatus.THINKING) }

            try {
                val reply = aiRepository.streamVisionAnalysis(
                    bitmap = bitmap,
                    userQuestion = prompt,
                    language = settings.voiceLanguage,
                    persona = settings.persona,
                    modelTier = settings.aiModelTier
                ) { partial ->
                    _uiState.update { it.copy(streamingReply = partial) }
                }

                if (reply.isNotBlank()) {
                    recordTurn("[Photo Vision] $prompt", reply)
                    chatCache.saveMessage(
                        ChatMessage(
                            isUser = false,
                            text = reply,
                            actionBadge = "VISION • ${settings.aiModelTier.shortBadge}"
                        )
                    )
                    if (settings.ttsEnabled || settings.autoSpeakReads) {
                        voiceEngine.speak(reply, settings.voiceLanguage)
                    }
                } else {
                    chatCache.saveMessage(
                        ChatMessage(
                            isUser = false,
                            text = "Photo analyze nahi ho paayi Sir. Ek aur saaf photo try karein?",
                            isError = true
                        )
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Vision analysis timed out", e)
                val msg = "Photo analyze karne me network timeout ho gaya Sir. Dobara try karein?"
                _uiState.update { it.copy(errorNotice = msg) }
                chatCache.saveMessage(ChatMessage(isUser = false, text = msg, isError = true))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vision analysis failed", e)
                val msg = e.localizedMessage ?: "Vision AI failed."
                _uiState.update { it.copy(errorNotice = msg) }
                chatCache.saveMessage(ChatMessage(isUser = false, text = msg, isError = true))
            } finally {
                isProcessingAi = false
                _uiState.update {
                    it.copy(
                        streamingReply = "",
                        status = if (voiceEngine.isSpeaking.value) {
                            JarvisStatus.SPEAKING
                        } else {
                            JarvisStatus.STANDBY
                        }
                    )
                }
            }
        }
    }

    fun predictFuture(
        userName: String,
        zodiacSign: ZodiacSign,
        birthDetails: String,
        focusArea: FutureFocusArea,
        customQuestion: String,
        saveUserBubble: Boolean = true
    ) {
        if (isProcessingAi || _uiState.value.isGeneratingFuture) {
            val busyMsg = "J.A.R.V.I.S. is completing the current neural calculation, please wait a moment."
            _uiState.update { it.copy(futureError = busyMsg, errorNotice = busyMsg) }
            return
        }
        val settings = _uiState.value.settings
        val lang = settings.voiceLanguage
        val cleanName = userName.trim().ifBlank { "Sir" }
        val cleanQuestion = customQuestion.trim()

        voiceEngine.stopSpeaking(notifyCompletion = false)
        _uiState.update {
            it.copy(
                isGeneratingFuture = true,
                futureError = null,
                errorNotice = null,
                streamingReply = ""
            )
        }

        scope.launch {
            if (saveUserBubble) {
                val userPromptSummary = buildString {
                    append("Future Oracle Scan: ${focusArea.displayName}")
                    if (zodiacSign != ZodiacSign.AUTO) append(" • ${zodiacSign.displayName}")
                    if (cleanQuestion.isNotBlank()) append(" — $cleanQuestion")
                }
                chatCache.saveMessage(
                    ChatMessage(
                        isUser = true,
                        text = userPromptSummary,
                        actionBadge = "FUTURE ORACLE"
                    )
                )
            }
            isProcessingAi = true
            _uiState.update { it.copy(status = JarvisStatus.THINKING) }

            try {
                val dateLabel = SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(Date())
                val report = aiRepository.generateFuturePrediction(
                    userName = cleanName,
                    zodiacSign = zodiacSign,
                    birthDetails = birthDetails,
                    focusArea = focusArea,
                    customQuestion = cleanQuestion,
                    language = lang,
                    persona = settings.persona,
                    currentDateLabel = dateLabel
                )

                val summaryText = buildString {
                    appendLine("${report.headline} (${report.timeframe})")
                    appendLine("Luck Alignment: ${report.luckScore}% • Lucky No: ${report.luckyNumber} • Color: ${report.luckyColor} • Time: ${report.luckyTime}")
                    if (report.spokenSummary.isNotBlank()) {
                        appendLine()
                        append(report.spokenSummary)
                    }
                }.trim()

                recordTurn(
                    "Future prediction (${focusArea.displayName}): $cleanQuestion",
                    report.spokenSummary.ifBlank { summaryText }
                )
                _uiState.update { it.copy(latestFutureReport = report, futureError = null) }
                chatCache.saveMessage(
                    ChatMessage(
                        isUser = false,
                        text = summaryText,
                        actionBadge = "FUTURE_ORACLE • ${report.luckScore}% LUCK"
                    )
                )
                val speechText = report.spokenSummary.ifBlank { summaryText }
                if (settings.ttsEnabled || settings.autoSpeakReads) {
                    voiceEngine.speak(speechText, lang)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Future prediction timed out", e)
                val msg = "Quantum Future scan timed out Sir. Network check karke dobara try karein."
                _uiState.update { it.copy(futureError = msg, errorNotice = msg) }
                chatCache.saveMessage(ChatMessage(isUser = false, text = msg, isError = true))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Future prediction failed", e)
                val msg = e.localizedMessage ?: "Future Oracle prediction failed."
                _uiState.update { it.copy(futureError = msg, errorNotice = msg) }
                chatCache.saveMessage(ChatMessage(isUser = false, text = msg, isError = true))
            } finally {
                isProcessingAi = false
                _uiState.update {
                    it.copy(
                        isGeneratingFuture = false,
                        streamingReply = "",
                        status = if (voiceEngine.isSpeaking.value) {
                            JarvisStatus.SPEAKING
                        } else {
                            JarvisStatus.STANDBY
                        }
                    )
                }
            }
        }
    }

    fun analyzePalmOrPhotoFuture(bitmap: Bitmap, userName: String) {
        if (isProcessingAi || _uiState.value.isGeneratingFuture) {
            val busyMsg = "J.A.R.V.I.S. is processing the current directive, please wait a moment."
            _uiState.update { it.copy(futureError = busyMsg, errorNotice = busyMsg) }
            return
        }
        val cleanName = userName.trim().ifBlank { "Sir" }
        val settings = _uiState.value.settings
        val lang = settings.voiceLanguage
        val prompt = when (lang) {
            VoiceLanguage.HINDI ->
                "$cleanName के हाथ/हथेली या फोटो के आधार पर सकारात्मक, प्रेरणादायक और मज़ेदार भविष्यफल व व्यक्तित्व विश्लेषण (Palmistry & Aura Future Reading) हिंदी में बताओ। करियर, किस्मत, सेहत और लकी टिप्स शामिल करें (मनोरंजन व मार्गदर्शन के रूप में)।"
            VoiceLanguage.HINGLISH ->
                "$cleanName ki is palm/photo ko scan karke positive, insightful aur engaging Bhavishyavani / Aura & Palmistry future reading Hinglish me batao. Career, luck, relationships aur lucky tip cover karo (as uplifting guidance)."
            VoiceLanguage.ENGLISH ->
                "Analyze this palm or personal photo for $cleanName and deliver an uplifting, insightful palmistry & aura future reading covering career momentum, lucky energy, relationships, and next opportunities."
        }

        voiceEngine.stopSpeaking(notifyCompletion = false)
        _uiState.update { it.copy(futureError = null, errorNotice = null, streamingReply = "") }

        scope.launch {
            chatCache.saveMessage(
                ChatMessage(
                    isUser = true,
                    text = "Palm / Aura Future Scan ($cleanName)",
                    actionBadge = "PALM FUTURE SCAN"
                )
            )
            isProcessingAi = true
            _uiState.update { it.copy(isGeneratingFuture = true, status = JarvisStatus.THINKING) }

            try {
                val reply = aiRepository.streamVisionAnalysis(
                    bitmap = bitmap,
                    userQuestion = prompt,
                    language = lang,
                    persona = settings.persona,
                    modelTier = settings.aiModelTier
                ) { partial ->
                    _uiState.update { it.copy(streamingReply = partial) }
                }

                if (reply.isNotBlank()) {
                    recordTurn("[Palm/Photo Future Scan] $cleanName", reply)
                    chatCache.saveMessage(
                        ChatMessage(
                            isUser = false,
                            text = reply,
                            actionBadge = "PALM ORACLE • ${settings.aiModelTier.shortBadge}"
                        )
                    )
                    if (settings.ttsEnabled || settings.autoSpeakReads) {
                        voiceEngine.speak(reply, lang)
                    }
                } else {
                    val msg = "Palm/photo future scan complete nahi ho paaya Sir. Ek clear photo dubara select karein."
                    _uiState.update { it.copy(futureError = msg) }
                    chatCache.saveMessage(ChatMessage(isUser = false, text = msg, isError = true))
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Palm future scan timed out", e)
                val msg = "Palm scan network timeout ho gaya Sir. Dobara try karein?"
                _uiState.update { it.copy(futureError = msg, errorNotice = msg) }
                chatCache.saveMessage(ChatMessage(isUser = false, text = msg, isError = true))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Palm future scan failed", e)
                val msg = e.localizedMessage ?: "Palm future scan failed."
                _uiState.update { it.copy(futureError = msg, errorNotice = msg) }
                chatCache.saveMessage(ChatMessage(isUser = false, text = msg, isError = true))
            } finally {
                isProcessingAi = false
                _uiState.update {
                    it.copy(
                        isGeneratingFuture = false,
                        streamingReply = "",
                        status = if (voiceEngine.isSpeaking.value) {
                            JarvisStatus.SPEAKING
                        } else {
                            JarvisStatus.STANDBY
                        }
                    )
                }
            }
        }
    }

    fun submitQuery(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isEmpty()) return
        if (isProcessingAi || _uiState.value.isGeneratingFuture) {
            _uiState.update {
                it.copy(errorNotice = "J.A.R.V.I.S. is completing the current directive, please wait a moment.")
            }
            return
        }

        voiceEngine.stopSpeaking(notifyCompletion = false)
        _uiState.update { it.copy(errorNotice = null, streamingReply = "") }

        scope.launch {
            chatCache.saveMessage(ChatMessage(isUser = true, text = query))
            val settings = _uiState.value.settings
            val lang = settings.voiceLanguage

            if (isApkRequest(query)) {
                val apkReply = when (lang) {
                    VoiceLanguage.HINDI -> "सर, यह रहा Jarvis AI का असली Android APK कार्ड। नीचे 'Download APK' दबाकर सीधे डाउनलोड या दोस्तों के साथ शेयर करें!"
                    VoiceLanguage.HINGLISH -> "Sir, yeh raha Jarvis AI ka verified Android APK card! Neeche 'Download APK' button dabakar save ya share karein."
                    VoiceLanguage.ENGLISH -> "Here is the verified Jarvis AI Android APK card, Sir. Tap Download APK below to save or share it directly."
                }
                recordTurn(query, apkReply)
                chatCache.saveMessage(
                    ChatMessage(
                        isUser = false,
                        text = apkReply,
                        actionBadge = "APK_EXPORT"
                    )
                )
                if (settings.ttsEnabled) {
                    voiceEngine.speak(apkReply, lang)
                }
                return@launch
            }

            // Direct "Read Aloud: <text>" command -> immediately speaks whatever text is provided
            val directReadText = extractDirectReadText(query)
            if (directReadText != null) {
                recordTurn(query, directReadText)
                chatCache.saveMessage(
                    ChatMessage(
                        isUser = false,
                        text = directReadText,
                        actionBadge = "READ ALOUD • ${settings.voiceProfile.shortBadge}"
                    )
                )
                voiceEngine.speak(directReadText, lang)
                return@launch
            }

            // Voice Changer voice command detection
            val requestedVoice = matchVoiceProfileCommand(query)
            if (requestedVoice != null) {
                setVoiceProfile(requestedVoice, speakPreview = false)
                val reply = when (lang) {
                    VoiceLanguage.HINDI -> "लो सर! अब मेरी आवाज़ ${requestedVoice.displayName} मोड में बदल गई है।"
                    VoiceLanguage.HINGLISH -> "Done Sir! Ab meri voice ${requestedVoice.displayName} mode me change ho gayi hai!"
                    VoiceLanguage.ENGLISH -> "Voice changed to ${requestedVoice.displayName} mode, Sir."
                }
                recordTurn(query, reply)
                chatCache.saveMessage(
                    ChatMessage(
                        isUser = false,
                        text = reply,
                        actionBadge = "VOICE FX • ${requestedVoice.shortBadge}"
                    )
                )
                voiceEngine.speak(reply, lang)
                return@launch
            }

            // Future prediction / Bhavishyavani / Rashifal voice or text intent
            if (isFutureRequest(query)) {
                predictFuture(
                    userName = "Sir",
                    zodiacSign = ZodiacSign.AUTO,
                    birthDetails = "",
                    focusArea = FutureFocusArea.CUSTOM_QUESTION,
                    customQuestion = query,
                    saveUserBubble = false
                )
                return@launch
            }

            // 1) Instant zero-latency execution for single or multi-step phone commands
            val instantSteps = deviceControlManager.matchInstantCommands(query)
            if (instantSteps != null) {
                val needsAiStep = instantSteps.any {
                    it.action == DeviceActionType.READ_SCREEN || it.action == DeviceActionType.READ_CLIPBOARD
                }
                if (needsAiStep) {
                    isProcessingAi = true
                    _uiState.update { it.copy(status = JarvisStatus.THINKING) }
                }
                try {
                    executeCommandSteps(
                        steps = instantSteps,
                        rawQuery = query,
                        aiHumanReply = "",
                        settings = settings
                    )
                } finally {
                    if (needsAiStep) {
                        isProcessingAi = false
                        _uiState.update {
                            it.copy(
                                streamingReply = "",
                                status = if (voiceEngine.isSpeaking.value) {
                                    JarvisStatus.SPEAKING
                                } else {
                                    JarvisStatus.STANDBY
                                }
                            )
                        }
                    }
                }
                return@launch
            }

            // 2) Single-call Gemini routing + multi-command extraction + human reaction
            isProcessingAi = true
            _uiState.update { it.copy(status = JarvisStatus.THINKING) }

            try {
                val contextText = recentContextTurns.joinToString("\n")
                val route = aiRepository.routeAndReactFast(
                    userQuery = query,
                    recentContext = contextText,
                    language = lang,
                    persona = settings.persona,
                    modelTier = settings.aiModelTier
                )

                if (route.steps.isNotEmpty()) {
                    executeCommandSteps(
                        steps = route.steps,
                        rawQuery = query,
                        aiHumanReply = route.humanReply,
                        settings = settings
                    )
                } else if (!route.needsDeepAnswer && route.humanReply.isNotBlank()) {
                    recordTurn(query, route.humanReply)
                    chatCache.saveMessage(
                        ChatMessage(
                            isUser = false,
                            text = route.humanReply,
                            actionBadge = "${settings.persona.shortBadge} • ${settings.aiModelTier.shortBadge}"
                        )
                    )
                    if (settings.ttsEnabled) {
                        voiceEngine.speak(route.humanReply, lang)
                    }
                } else {
                    val reply = aiRepository.streamChatReply(
                        userQuery = query,
                        history = sessionHistory.toList(),
                        language = lang,
                        persona = settings.persona,
                        modelTier = settings.aiModelTier
                    ) { partial ->
                        _uiState.update { it.copy(streamingReply = partial) }
                    }

                    if (reply.isNotBlank()) {
                        recordTurn(query, reply)
                        chatCache.saveMessage(
                            ChatMessage(
                                isUser = false,
                                text = reply,
                                actionBadge = "${settings.persona.shortBadge} • ${settings.aiModelTier.shortBadge}"
                            )
                        )
                        if (settings.ttsEnabled) {
                            voiceEngine.speak(reply, lang)
                        }
                    } else {
                        chatCache.saveMessage(
                            ChatMessage(
                                isUser = false,
                                text = "Sorry Sir, kuch response nahi aaya. Ek baar phir boliye?",
                                isError = true
                            )
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Jarvis AI timed out after fallback attempt", e)
                val msg = "Thoda network slow lag raha hai Sir, request time out ho gayi. Dobara try karein?"
                _uiState.update { it.copy(errorNotice = msg) }
                chatCache.saveMessage(ChatMessage(isUser = false, text = msg, isError = true))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Jarvis AI processing failed", e)
                val msg = e.localizedMessage ?: "AI processing failed."
                _uiState.update { it.copy(errorNotice = msg) }
                chatCache.saveMessage(ChatMessage(isUser = false, text = msg, isError = true))
            } finally {
                isProcessingAi = false
                _uiState.update {
                    it.copy(
                        streamingReply = "",
                        status = if (voiceEngine.isSpeaking.value) {
                            JarvisStatus.SPEAKING
                        } else {
                            JarvisStatus.STANDBY
                        }
                    )
                }
            }
        }
    }

    private suspend fun executeCommandSteps(
        steps: List<JarvisCommandStep>,
        rawQuery: String,
        aiHumanReply: String,
        settings: JarvisSettings
    ) {
        val language = settings.voiceLanguage
        val results = mutableListOf<ActionResult>()
        var screenSummaryResult: String? = null
        var clipboardSummaryResult: String? = null

        for ((index, step) in steps.withIndex()) {
            when (step.action) {
                DeviceActionType.READ_SCREEN -> {
                    val summary = readScreenAndReturnSummary(rawQuery, settings)
                    if (summary != null) {
                        screenSummaryResult = summary.first
                        results.add(summary.second)
                    } else {
                        return
                    }
                }
                DeviceActionType.READ_CLIPBOARD -> {
                    val summary = readClipboardAndReturnSummary(rawQuery, settings)
                    clipboardSummaryResult = summary.first
                    results.add(summary.second)
                }
                else -> {
                    val result = deviceControlManager.executeAction(step.action, step.parameter, rawQuery)
                    results.add(result)
                    if (result.requiresAccessibility) {
                        _uiState.update { it.copy(showAccessibilityPrompt = true) }
                    }
                }
            }

            if (index < steps.lastIndex) {
                val delayMs = when (step.action) {
                    DeviceActionType.OPEN_APP,
                    DeviceActionType.OPEN_CAMERA,
                    DeviceActionType.OPEN_MAPS_NAVIGATION,
                    DeviceActionType.OPEN_SYSTEM_SETTINGS,
                    DeviceActionType.OPEN_WIFI_SETTINGS,
                    DeviceActionType.OPEN_BLUETOOTH_SETTINGS,
                    DeviceActionType.GO_HOME,
                    DeviceActionType.OPEN_RECENTS,
                    DeviceActionType.OPEN_NOTIFICATIONS -> 850L
                    else -> 180L
                }
                delay(delayMs)
            }
        }

        val allExecuted = results.all { it.executed }
        val badgeText = if (results.size > 1) {
            val doneCount = results.count { it.executed }
            val names = results.joinToString(" • ") { it.badgeText }
            "MULTI ($doneCount/${results.size}): $names"
        } else {
            results.firstOrNull()?.badgeText ?: "ACTION"
        }

        val finalReply = when {
            screenSummaryResult != null -> screenSummaryResult
            clipboardSummaryResult != null -> clipboardSummaryResult
            !allExecuted -> results.firstOrNull { !it.executed }?.systemDetail
                ?: "Kuch action execute nahi ho paaye, Sir."
            aiHumanReply.isNotBlank() && results.none {
                it.actionType == DeviceActionType.BATTERY_STATUS || it.actionType == DeviceActionType.TIME_CHECK
            } -> aiHumanReply
            aiHumanReply.isNotBlank() -> {
                val extraInfo = results
                    .filter { it.actionType == DeviceActionType.BATTERY_STATUS || it.actionType == DeviceActionType.TIME_CHECK }
                    .joinToString(" ") { it.systemDetail }
                "$aiHumanReply $extraInfo".trim()
            }
            else -> buildWarmHumanConfirmation(results, language)
        }

        recordTurn(rawQuery, finalReply)
        chatCache.saveMessage(
            ChatMessage(
                isUser = false,
                text = finalReply,
                actionBadge = badgeText,
                isError = !allExecuted
            )
        )
        val isReadAction = results.any {
            it.actionType == DeviceActionType.READ_SCREEN || it.actionType == DeviceActionType.READ_CLIPBOARD
        }
        refreshTelemetry()
        if (settings.ttsEnabled || (isReadAction && settings.autoSpeakReads)) {
            voiceEngine.speak(finalReply, language)
        }
    }

    private suspend fun readClipboardAndReturnSummary(
        query: String,
        settings: JarvisSettings
    ): Pair<String, ActionResult> {
        val clip = deviceControlManager.readClipboardText()
        if (clip.isNullOrBlank()) {
            val emptyMsg = when (settings.voiceLanguage) {
                VoiceLanguage.HINDI -> "सर, आपका क्लिपबोर्ड अभी खाली है। पहले कोई टेक्स्ट कॉपी करें।"
                VoiceLanguage.HINGLISH -> "Sir, clipboard abhi khaali hai. Pehle kuch text copy kar lijiye!"
                VoiceLanguage.ENGLISH -> "Your clipboard is currently empty, Sir."
            }
            return emptyMsg to ActionResult(
                DeviceActionType.READ_CLIPBOARD,
                false,
                "CLIPBOARD EMPTY",
                emptyMsg
            )
        }
        val summary = aiRepository.streamClipboardInsight(
            clipboardText = clip,
            userQuestion = query,
            language = settings.voiceLanguage,
            persona = settings.persona,
            modelTier = settings.aiModelTier
        ) { partial ->
            _uiState.update { it.copy(streamingReply = partial) }
        }
        val finalMsg = summary.ifBlank { clip }
        return finalMsg to ActionResult(
            DeviceActionType.READ_CLIPBOARD,
            true,
            "CLIPBOARD AI",
            finalMsg
        )
    }

    private suspend fun readScreenAndReturnSummary(
        query: String,
        settings: JarvisSettings
    ): Pair<String, ActionResult>? {
        val language = settings.voiceLanguage
        val snapshot = deviceControlManager.captureScreenSnapshot()
        val connected = JarvisAccessibilityService.isConnected.value && JarvisAccessibilityService.instance != null
        if (!connected || snapshot == null) {
            _uiState.update { it.copy(showAccessibilityPrompt = true) }
            val enabledInSystem = deviceControlManager.isAccessibilityEnabledInSystem()
            val msg = if (enabledInSystem) {
                "Jarvis Accessibility Settings me ON hai, bas Android service bind hone ke liye ek baar OFF karke ON kar dijiye."
            } else {
                when (language) {
                    VoiceLanguage.HINDI -> "सर, स्क्रीन पढ़ने के लिए कृपया Accessibility में 'Jarvis Screen & Voice Control' चालू कर दीजिए।"
                    VoiceLanguage.HINGLISH -> "Sir, screen padhne ke liye bas ek baar Accessibility settings me 'Jarvis Screen & Voice Control' ON kar dijiye!"
                    VoiceLanguage.ENGLISH -> "Please enable 'Jarvis Screen & Voice Control' in Accessibility Settings so I can read your screen, Sir."
                }
            }
            chatCache.saveMessage(
                ChatMessage(
                    isUser = false,
                    text = msg,
                    actionBadge = "ACCESSIBILITY REQUIRED",
                    isError = true
                )
            )
            if (settings.ttsEnabled) {
                voiceEngine.speak(msg, language)
            }
            return null
        }

        val summary = aiRepository.streamScreenReading(
            snapshot = snapshot,
            userQuestion = query,
            language = language,
            persona = settings.persona,
            modelTier = settings.aiModelTier
        ) { partial ->
            _uiState.update { it.copy(streamingReply = partial) }
        }
        val finalSummary = summary.ifBlank { snapshot.toReadableSummary(400) }
        return finalSummary to ActionResult(
            actionType = DeviceActionType.READ_SCREEN,
            executed = true,
            badgeText = "SCREEN: ${snapshot.appLabel}",
            systemDetail = finalSummary
        )
    }

    private fun extractDirectReadText(query: String): String? {
        val match = Regex("^(?i)(?:read aloud|read this|read|padho|padhkar sunao|bolkar sunao|bolo)\\s*[:\\-]\\s*(.+)$")
            .find(query.trim())
        return match?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun matchVoiceProfileCommand(query: String): VoiceProfile? {
        val lower = query.lowercase()
        val asksVoice = lower.contains("voice") || lower.contains("awaz") || lower.contains("aawaz") || lower.contains("आवाज़")
        if (!asksVoice) return null
        return when {
            lower.contains("robot") || lower.contains("titan") || lower.contains("रोबोट") -> VoiceProfile.DEEP_ROBOT
            lower.contains("chipmunk") || lower.contains("cartoon") || lower.contains("funny") || lower.contains("कार्टून") -> VoiceProfile.CHIPMUNK_FUN
            lower.contains("turbo") || lower.contains("fast") || lower.contains("तेज") -> VoiceProfile.HYPER_TURBO
            lower.contains("cinema") || lower.contains("movie") || lower.contains("narrator") -> VoiceProfile.CALM_CINEMA
            lower.contains("anime") || lower.contains("cute") || lower.contains("ladki") -> VoiceProfile.BRIGHT_ANIME
            lower.contains("alien") || lower.contains("bhoot") || lower.contains("scary") -> VoiceProfile.ALIEN_DRONE
            lower.contains("normal") || lower.contains("classic") || lower.contains("default") || lower.contains("jarvis") -> VoiceProfile.NORMAL_JARVIS
            else -> null
        }
    }

    private fun isApkRequest(query: String): Boolean {
        val lower = query.lowercase()
        val mentionsApk = Regex("\\bapk\\b").containsMatchIn(lower) ||
            "एपीके" in lower ||
            "download app" in lower ||
            "app download" in lower ||
            "install file" in lower
        return mentionsApk
    }

    private fun isFutureRequest(query: String): Boolean {
        val lower = query.lowercase()
        val keywords = listOf(
            "future",
            "bhavishya",
            "bhavishyavani",
            "rashifal",
            "horoscope",
            "kundli",
            "kismat",
            "destiny",
            "fortune",
            "भविष्य",
            "भविष्यवाणी",
            "राशिफल",
            "किस्मत",
            "कुंडली"
        )
        return keywords.any { it in lower }
    }

    private fun recordTurn(userText: String, jarvisText: String) {
        sessionHistory.add(content("user") { text(userText) })
        sessionHistory.add(content("model") { text(jarvisText) })
        while (sessionHistory.size > 16) {
            sessionHistory.removeAt(0)
        }
        recentContextTurns.addLast("User: $userText\nJarvis: $jarvisText")
        while (recentContextTurns.size > 4) {
            recentContextTurns.removeFirst()
        }
    }

    private fun buildWarmHumanConfirmation(
        results: List<ActionResult>,
        language: VoiceLanguage
    ): String {
        if (results.size > 1) {
            val details = results.joinToString(", ") { it.badgeText.lowercase() }
            return when (language) {
                VoiceLanguage.HINDI -> "जी सर, सब हो गया! ($details)"
                VoiceLanguage.HINGLISH -> "Lo ji Sir, saare kaam kar diye: $details!"
                VoiceLanguage.ENGLISH -> "All done, Sir! Executed: $details."
            }
        }
        val single = results.firstOrNull() ?: return "Done, Sir!"
        val action = single.actionType
        val detail = single.systemDetail
        return when (language) {
            VoiceLanguage.HINDI -> when (action) {
                DeviceActionType.TORCH_ON -> "लो जी सर, टॉर्च जला दी है!"
                DeviceActionType.TORCH_OFF -> "जी सर, टॉर्च बंद कर दी।"
                DeviceActionType.BATTERY_STATUS -> "अभी $detail"
                DeviceActionType.TIME_CHECK -> "अभी का समय: $detail"
                DeviceActionType.SET_ALARM -> "बिल्कुल सर, अलार्म सेटअप खोल दिया है।"
                DeviceActionType.SET_TIMER -> "जी सर, टाइमर तैयार है!"
                DeviceActionType.OPEN_WIFI_SETTINGS -> "वाई-फाई सेटिंग्स खोल दी हैं, सर।"
                DeviceActionType.OPEN_BLUETOOTH_SETTINGS -> "ब्लूटूथ सेटिंग्स खोल दी हैं, सर।"
                DeviceActionType.MEDIA_PLAY_PAUSE -> "जी सर, म्यूजिक प्ले-पॉज़ कर दिया!"
                DeviceActionType.MEDIA_NEXT -> "अगला गाना लगा दिया सर!"
                DeviceActionType.MEDIA_PREVIOUS -> "पिछला गाना लगा दिया सर!"
                DeviceActionType.OPEN_CAMERA -> "कैमरा खोल दिया है सर!"
                DeviceActionType.OPEN_MAPS_NAVIGATION -> "गूगल मैप्स नेविगेशन शुरू कर दिया सर!"
                DeviceActionType.GO_HOME -> "जी सर, होम स्क्रीन पर आ गए।"
                DeviceActionType.GO_BACK -> "चलिए, पीछे आ गए सर।"
                DeviceActionType.SCROLL_DOWN -> "जी, थोड़ा नीचे स्क्रॉल कर दिया।"
                DeviceActionType.SCROLL_UP -> "जी, ऊपर स्क्रॉल कर दिया।"
                DeviceActionType.TAKE_SCREENSHOT -> "स्क्रीनशॉट ले लिया सर!"
                DeviceActionType.VOLUME_UP -> "आवाज़ बढ़ा दी है सर! $detail"
                DeviceActionType.VOLUME_DOWN -> "आवाज़ कम कर दी है सर। $detail"
                DeviceActionType.VOLUME_MUTE -> "ठीक है सर, आवाज़ म्यूट कर दी।"
                else -> detail
            }
            VoiceLanguage.HINGLISH -> when (action) {
                DeviceActionType.TORCH_ON -> "Lo ji Sir, flashlight ON kar di!"
                DeviceActionType.TORCH_OFF -> "Done Sir, flashlight band kar di."
                DeviceActionType.BATTERY_STATUS -> "Abhi $detail"
                DeviceActionType.TIME_CHECK -> "Sir, $detail"
                DeviceActionType.SET_ALARM -> "Bilkul Sir, alarm setup khol diya hai!"
                DeviceActionType.SET_TIMER -> "Done Sir, timer set karne ke liye screen khol di."
                DeviceActionType.OPEN_WIFI_SETTINGS -> "Wi-Fi settings khol di hain, Sir."
                DeviceActionType.OPEN_BLUETOOTH_SETTINGS -> "Bluetooth settings khol di hain, Sir."
                DeviceActionType.MEDIA_PLAY_PAUSE -> "Music play/pause kar diya Sir!"
                DeviceActionType.MEDIA_NEXT -> "Next gaana laga diya Sir!"
                DeviceActionType.MEDIA_PREVIOUS -> "Pichla gaana laga diya Sir!"
                DeviceActionType.OPEN_CAMERA -> "Camera khol diya hai Sir, smile please!"
                DeviceActionType.OPEN_MAPS_NAVIGATION -> "Google Maps par rasta khol diya Sir!"
                DeviceActionType.GO_HOME -> "Aa gaye Home screen par, Sir!"
                DeviceActionType.GO_BACK -> "Ho gaya back, Sir."
                DeviceActionType.SCROLL_DOWN -> "Lo ji, niche scroll kar diya."
                DeviceActionType.SCROLL_UP -> "Upar scroll kar diya, Sir."
                DeviceActionType.TAKE_SCREENSHOT -> "Screenshot le liya, Sir!"
                DeviceActionType.VOLUME_UP -> "Awaz badha di hai Sir! $detail"
                DeviceActionType.VOLUME_DOWN -> "Awaz thodi kam kar di hai Sir. $detail"
                DeviceActionType.VOLUME_MUTE -> "Chalo, mute kar diya Sir."
                else -> detail
            }
            VoiceLanguage.ENGLISH -> when (action) {
                DeviceActionType.TORCH_ON -> "Flashlight is on, Sir!"
                DeviceActionType.TORCH_OFF -> "Flashlight turned off, Sir."
                else -> detail
            }
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: JarvisAssistantCore? = null

        fun getInstance(context: Context): JarvisAssistantCore {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: JarvisAssistantCore(context).also { INSTANCE = it }
            }
        }
    }
}
