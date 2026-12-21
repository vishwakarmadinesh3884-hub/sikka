package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.catalog.JarvisGuideCatalog
import com.example.data.core.JarvisUiState
import com.example.model.Hologram3DMode
import com.example.model.HudColorTheme
import com.example.model.JarvisAiModelTier
import com.example.model.JarvisPersona
import com.example.model.SuperRoutine
import com.example.model.VoiceProfile
import java.util.Locale

private val unlimitedAiTemplates = listOf(
    "Hindi ↔ EN Translate" to "Is sentence ko natural English aur Hindi dono me translate karo: Main aaj ek naya AI project bana raha hoon",
    "Shayari & Motivation" to "Ek zabardast motivational shayari aur positive thought sunao",
    "Smart Study Solver" to "Newton ke 3 laws aasan Hinglish me example ke sath samjhao",
    "Code Architect" to "Kotlin Jetpack Compose me ek glowing animated button ka clean code likho",
    "Daily News & Tech" to "Aaj ke top 3 futuristic AI trends simple Hindi me batao",
    "Fitness & Diet Plan" to "Mere liye ek simple 1-day Indian high-protein vegetarian diet plan banao"
)

@Composable
fun SuperPowerStudioSheet(
    state: JarvisUiState,
    onSelectVoiceProfile: (VoiceProfile) -> Unit,
    onCustomVoiceChange: (Float, Float, Boolean) -> Unit,
    onPreviewVoice: (VoiceProfile) -> Unit,
    onSelectHologramMode: (Hologram3DMode) -> Unit,
    onSelectHudTheme: (HudColorTheme) -> Unit,
    onToggleAutoSpeakReads: (Boolean) -> Unit,
    onReadAndSpeakText: (String) -> Unit,
    onSelectModelTier: (JarvisAiModelTier) -> Unit,
    onSelectPersona: (JarvisPersona) -> Unit,
    onRunRoutine: (SuperRoutine) -> Unit,
    onRunPromptTemplate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activePitch = if (state.settings.voiceProfile == VoiceProfile.CUSTOM) {
        state.settings.customPitch
    } else {
        state.settings.voiceProfile.pitch
    }
    val activeSpeed = if (state.settings.voiceProfile == VoiceProfile.CUSTOM) {
        state.settings.customSpeed
    } else {
        state.settings.voiceProfile.speechRate
    }

    var pitchSlider by remember(state.settings.voiceProfile, state.settings.customPitch) {
        mutableFloatStateOf(activePitch)
    }
    var speedSlider by remember(state.settings.voiceProfile, state.settings.customSpeed) {
        mutableFloatStateOf(activeSpeed)
    }
    var customReadDraft by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Super Jarvis FX & Unlimited Studio",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }

        // 1. Voice Changer Studio
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Real-Time Voice Changer",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    FilledTonalButton(
                        onClick = { onPreviewVoice(state.settings.voiceProfile) },
                        modifier = Modifier.testTag("test_voice_changer_button"),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.tertiary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Test selected voice",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Test Voice", style = MaterialTheme.typography.labelLarge)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoiceProfile.entries.forEach { profile ->
                        val selected = state.settings.voiceProfile == profile
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectVoiceProfile(profile) },
                            modifier = Modifier.testTag("voice_profile_${profile.name.lowercase()}"),
                            label = { Text(profile.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.tertiary
                            )
                        )
                    }
                }

                Text(
                    text = state.settings.voiceProfile.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Voice Pitch: ${String.format(Locale.US, "%.2fx", pitchSlider)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Speed: ${String.format(Locale.US, "%.2fx", speedSlider)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                Slider(
                    value = pitchSlider,
                    onValueChange = { pitchSlider = it },
                    onValueChangeFinished = {
                        onCustomVoiceChange(pitchSlider, speedSlider, true)
                    },
                    valueRange = 0.5f..2.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )

                Slider(
                    value = speedSlider,
                    onValueChange = { speedSlider = it },
                    onValueChangeFinished = {
                        onCustomVoiceChange(pitchSlider, speedSlider, true)
                    },
                    valueRange = 0.5f..2.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.secondary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary
                    )
                )
            }
        }

        // 2. 3D Hologram & Neon Theme Studio
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.ViewInAr,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "3D Hologram Animation Mode",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Hologram3DMode.entries.forEach { mode ->
                        val selected = state.settings.hologramMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectHologramMode(mode) },
                            modifier = Modifier.testTag("hologram_mode_${mode.name.lowercase()}"),
                            label = { Text(mode.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.secondary
                            )
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "HUD Neon Glow Theme",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HudColorTheme.entries.forEach { theme ->
                        val selected = state.settings.hudTheme == theme
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectHudTheme(theme) },
                            modifier = Modifier.testTag("hud_theme_${theme.name.lowercase()}"),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.ColorLens,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(theme.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }
        }

        // 3. Read-Aloud Engine ("Jo Bhi Read Kare Usko Bole")
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RecordVoiceOver,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Speak Everything Read (Auto-Bole)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Screen, Clipboard aur Photo Vision read karke turant bolega",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.settings.autoSpeakReads,
                        onCheckedChange = onToggleAutoSpeakReads,
                        modifier = Modifier.testTag("auto_speak_reads_switch")
                    )
                }

                OutlinedTextField(
                    value = customReadDraft,
                    onValueChange = { customReadDraft = it },
                    label = { Text("Yahan koi bhi text likhein ya paste karein") },
                    placeholder = { Text("Jarvis isko aapki chuni hui voice me bolkar sunayega…") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_read_aloud_input"),
                    maxLines = 3
                )

                Button(
                    onClick = {
                        if (customReadDraft.isNotBlank()) {
                            onReadAndSpeakText(customReadDraft)
                            customReadDraft = ""
                        }
                    },
                    enabled = customReadDraft.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("read_aloud_now_button"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Read & Speak Aloud Now")
                }
            }
        }

        // 4. Gemini Model & Personality
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Psychology,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Gemini Neural Engine & Persona",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            JarvisAiModelTier.entries.forEach { tier ->
                val selected = state.settings.aiModelTier == tier
                FilterChip(
                    selected = selected,
                    onClick = { onSelectModelTier(tier) },
                    label = { Text(tier.displayName) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            JarvisPersona.entries.forEach { persona ->
                val selected = state.settings.persona == persona
                FilterChip(
                    selected = selected,
                    onClick = { onSelectPersona(persona) },
                    label = { Text(persona.displayName) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.secondary
                    )
                )
            }
        }

        // 5. Unlimited AI Power Prompts
        Text(
            text = "Unlimited AI Power Modes",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            unlimitedAiTemplates.forEach { (label, prompt) ->
                FilledTonalButton(
                    onClick = { onRunPromptTemplate(prompt) },
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // 6. Super Routines
        Text(
            text = "Super Routines (Multi-Step Macros)",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        JarvisGuideCatalog.superRoutines.forEach { routine ->
            Surface(
                onClick = { onRunRoutine(routine) },
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = routine.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = routine.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "RUN",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
