package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.Hologram3DMode
import com.example.model.HudColorTheme
import com.example.model.JarvisAiModelTier
import com.example.model.JarvisPersona
import com.example.model.VoiceLanguage
import com.example.model.VoiceProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarvis_preferences")

data class JarvisSettings(
    val voiceLanguage: VoiceLanguage = VoiceLanguage.HINGLISH,
    val aiModelTier: JarvisAiModelTier = JarvisAiModelTier.AUTO_HYBRID,
    val persona: JarvisPersona = JarvisPersona.STARK_JARVIS,
    val voiceProfile: VoiceProfile = VoiceProfile.NORMAL_JARVIS,
    val customPitch: Float = 1.0f,
    val customSpeed: Float = 1.04f,
    val hologramMode: Hologram3DMode = Hologram3DMode.STARK_HELMET_3D,
    val hudTheme: HudColorTheme = HudColorTheme.CYBER_CYAN,
    val ttsEnabled: Boolean = true,
    val autoSpeakReads: Boolean = true,
    val liveTalkEnabled: Boolean = false,
    val floatingOrbEnabled: Boolean = true,
    val wakeGreeting: String = "J.A.R.V.I.S. Mark-VII online, Sir. All neural & tactical systems nominal."
)

class JarvisPreferencesRepository(private val context: Context) {

    private object Keys {
        val VOICE_LANGUAGE = stringPreferencesKey("voice_language")
        val AI_MODEL_TIER = stringPreferencesKey("ai_model_tier")
        val PERSONA = stringPreferencesKey("jarvis_persona_v2")
        val VOICE_PROFILE = stringPreferencesKey("voice_profile")
        val CUSTOM_PITCH = floatPreferencesKey("custom_pitch")
        val CUSTOM_SPEED = floatPreferencesKey("custom_speed")
        val HOLOGRAM_MODE = stringPreferencesKey("hologram_3d_mode_v2")
        val HUD_THEME = stringPreferencesKey("hud_color_theme")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val AUTO_SPEAK_READS = booleanPreferencesKey("auto_speak_reads")
        val LIVE_TALK_ENABLED = booleanPreferencesKey("live_talk_enabled")
        val FLOATING_ORB_ENABLED = booleanPreferencesKey("floating_orb_enabled")
        val WAKE_GREETING = stringPreferencesKey("wake_greeting_v2")
    }

    val settingsFlow: Flow<JarvisSettings> = context.jarvisDataStore.data.map { prefs ->
        val langName = prefs[Keys.VOICE_LANGUAGE] ?: VoiceLanguage.HINGLISH.name
        val language = VoiceLanguage.entries.firstOrNull { it.name == langName } ?: VoiceLanguage.HINGLISH

        val tierName = prefs[Keys.AI_MODEL_TIER] ?: JarvisAiModelTier.AUTO_HYBRID.name
        val modelTier = JarvisAiModelTier.entries.firstOrNull { it.name == tierName }
            ?: JarvisAiModelTier.AUTO_HYBRID

        val personaName = prefs[Keys.PERSONA] ?: JarvisPersona.STARK_JARVIS.name
        val persona = JarvisPersona.entries.firstOrNull { it.name == personaName }
            ?: JarvisPersona.STARK_JARVIS

        val voiceProfileName = prefs[Keys.VOICE_PROFILE] ?: VoiceProfile.NORMAL_JARVIS.name
        val voiceProfile = VoiceProfile.entries.firstOrNull { it.name == voiceProfileName }
            ?: VoiceProfile.NORMAL_JARVIS

        val customPitch = (prefs[Keys.CUSTOM_PITCH] ?: 1.0f).coerceIn(0.5f, 2.0f)
        val customSpeed = (prefs[Keys.CUSTOM_SPEED] ?: 1.04f).coerceIn(0.5f, 2.0f)

        val hologramName = prefs[Keys.HOLOGRAM_MODE] ?: Hologram3DMode.STARK_HELMET_3D.name
        val hologramMode = Hologram3DMode.entries.firstOrNull { it.name == hologramName }
            ?: Hologram3DMode.STARK_HELMET_3D

        val themeName = prefs[Keys.HUD_THEME] ?: HudColorTheme.CYBER_CYAN.name
        val hudTheme = HudColorTheme.entries.firstOrNull { it.name == themeName }
            ?: HudColorTheme.CYBER_CYAN

        val ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true
        val autoSpeakReads = prefs[Keys.AUTO_SPEAK_READS] ?: true
        val liveTalkEnabled = prefs[Keys.LIVE_TALK_ENABLED] ?: false
        val floatingOrbEnabled = prefs[Keys.FLOATING_ORB_ENABLED] ?: true
        val greeting = prefs[Keys.WAKE_GREETING]
            ?: "J.A.R.V.I.S. Mark-VII online, Sir. All neural & tactical systems nominal."
        JarvisSettings(
            voiceLanguage = language,
            aiModelTier = modelTier,
            persona = persona,
            voiceProfile = voiceProfile,
            customPitch = customPitch,
            customSpeed = customSpeed,
            hologramMode = hologramMode,
            hudTheme = hudTheme,
            ttsEnabled = ttsEnabled,
            autoSpeakReads = autoSpeakReads,
            liveTalkEnabled = liveTalkEnabled,
            floatingOrbEnabled = floatingOrbEnabled,
            wakeGreeting = greeting
        )
    }

    suspend fun setVoiceLanguage(language: VoiceLanguage) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.VOICE_LANGUAGE] = language.name
        }
    }

    suspend fun setAiModelTier(tier: JarvisAiModelTier) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.AI_MODEL_TIER] = tier.name
        }
    }

    suspend fun setPersona(persona: JarvisPersona) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.PERSONA] = persona.name
        }
    }

    suspend fun setVoiceProfile(profile: VoiceProfile) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.VOICE_PROFILE] = profile.name
        }
    }

    suspend fun setCustomVoiceTuning(pitch: Float, speed: Float) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.VOICE_PROFILE] = VoiceProfile.CUSTOM.name
            prefs[Keys.CUSTOM_PITCH] = pitch.coerceIn(0.5f, 2.0f)
            prefs[Keys.CUSTOM_SPEED] = speed.coerceIn(0.5f, 2.0f)
        }
    }

    suspend fun setHologramMode(mode: Hologram3DMode) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.HOLOGRAM_MODE] = mode.name
        }
    }

    suspend fun setHudTheme(theme: HudColorTheme) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.HUD_THEME] = theme.name
        }
    }

    suspend fun setTtsEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.TTS_ENABLED] = enabled
        }
    }

    suspend fun setAutoSpeakReads(enabled: Boolean) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.AUTO_SPEAK_READS] = enabled
        }
    }

    suspend fun setLiveTalkEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.LIVE_TALK_ENABLED] = enabled
            if (enabled) {
                prefs[Keys.TTS_ENABLED] = true
            }
        }
    }

    suspend fun setFloatingOrbEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.FLOATING_ORB_ENABLED] = enabled
        }
    }

    suspend fun setWakeGreeting(greeting: String) {
        context.jarvisDataStore.edit { prefs ->
            prefs[Keys.WAKE_GREETING] = greeting.trim()
        }
    }
}
