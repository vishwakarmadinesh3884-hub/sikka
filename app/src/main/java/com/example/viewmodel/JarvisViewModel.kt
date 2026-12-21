package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import com.example.data.core.JarvisAssistantCore
import com.example.data.core.JarvisUiState
import com.example.model.DeviceActionType
import com.example.model.FutureFocusArea
import com.example.model.Hologram3DMode
import com.example.model.HudColorTheme
import com.example.model.JarvisAiModelTier
import com.example.model.JarvisPersona
import com.example.model.SuperRoutine
import com.example.model.VoiceLanguage
import com.example.model.VoiceProfile
import com.example.model.ZodiacSign
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

    private val core = JarvisAssistantCore.getInstance(application)

    val uiState: StateFlow<JarvisUiState> = core.uiState
    val voiceDialogFallbackTrigger: SharedFlow<VoiceLanguage> = core.voiceDialogFallbackTrigger

    fun refreshTelemetry() = core.refreshTelemetry()
    fun dismissError() = core.dismissError()
    fun clearFutureError() = core.clearFutureError()
    fun dismissAccessibilityPrompt() = core.dismissAccessibilityPrompt()
    fun openAccessibilitySettings() = core.openAccessibilitySettings()
    fun startVoiceCapture() = core.startVoiceCapture()
    fun onVoiceDialogCancelled() = core.onVoiceDialogCancelled()
    fun stopVoiceCapture() = core.stopVoiceCapture()
    fun stopSpeaking() = core.stopSpeaking()
    fun speakText(text: String) = core.speakText(text)
    fun copyToClipboard(text: String): Boolean = core.copyToClipboard(text)
    fun shareText(text: String) = core.shareText(text)
    fun setVoiceLanguage(language: VoiceLanguage) = core.setVoiceLanguage(language)
    fun setAiModelTier(tier: JarvisAiModelTier) = core.setAiModelTier(tier)
    fun setPersona(persona: JarvisPersona) = core.setPersona(persona)
    fun setVoiceProfile(profile: VoiceProfile, speakPreview: Boolean = true) =
        core.setVoiceProfile(profile, speakPreview)
    fun setCustomVoiceTuning(pitch: Float, speed: Float, speakPreview: Boolean = false) =
        core.setCustomVoiceTuning(pitch, speed, speakPreview)
    fun previewVoiceChanger(profile: VoiceProfile) = core.previewVoiceChanger(profile)
    fun setHologramMode(mode: Hologram3DMode) = core.setHologramMode(mode)
    fun setHudTheme(theme: HudColorTheme) = core.setHudTheme(theme)
    fun setAutoSpeakReads(enabled: Boolean) = core.setAutoSpeakReads(enabled)
    fun readAndSpeakCustomText(text: String) = core.readAndSpeakCustomText(text)
    fun toggleTtsEnabled() = core.toggleTtsEnabled()
    fun setLiveTalkEnabled(enabled: Boolean) = core.setLiveTalkEnabled(enabled)
    fun setFloatingOrbEnabled(enabled: Boolean) = core.setFloatingOrbEnabled(enabled)
    fun updateWakeGreeting(greeting: String) = core.updateWakeGreeting(greeting)
    fun clearConversation() = core.clearConversation()
    fun readActiveScreenNow() = core.readActiveScreenNow()
    fun runSuperRoutine(routine: SuperRoutine) = core.runSuperRoutine(routine)
    fun analyzePhotoWithVision(bitmap: Bitmap, question: String) =
        core.analyzePhotoWithVision(bitmap, question)
    fun predictFuture(
        userName: String,
        zodiacSign: ZodiacSign,
        birthDetails: String,
        focusArea: FutureFocusArea,
        customQuestion: String
    ) = core.predictFuture(userName, zodiacSign, birthDetails, focusArea, customQuestion)
    fun analyzePalmOrPhotoFuture(bitmap: Bitmap, userName: String) =
        core.analyzePalmOrPhotoFuture(bitmap, userName)
    fun testDirectAction(action: DeviceActionType, sampleCommand: String, parameter: String? = null) =
        core.testDirectAction(action, sampleCommand, parameter)
    fun submitQuery(rawQuery: String) = core.submitQuery(rawQuery)
}
