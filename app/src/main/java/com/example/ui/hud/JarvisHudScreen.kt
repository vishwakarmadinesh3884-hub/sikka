package com.example.ui.hud

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.core.JarvisUiState
import com.example.model.ChatMessage
import com.example.model.FutureFocusArea
import com.example.model.FuturePredictionReport
import com.example.model.Hologram3DMode
import com.example.model.HudColorTheme
import com.example.model.JarvisAiModelTier
import com.example.model.JarvisPersona
import com.example.model.JarvisStatus
import com.example.model.SuperRoutine
import com.example.model.VoiceLanguage
import com.example.model.VoiceProfile
import com.example.model.ZodiacSign
import com.example.ui.components.ApkDownloadCard
import com.example.ui.components.FutureOracleSheet
import com.example.ui.components.FuturePredictionCard
import com.example.ui.components.StarkBracketBox
import com.example.ui.components.StarkCompassTelemetryBar
import com.example.ui.components.StarkVisorBackdrop
import com.example.ui.components.SuperPowerStudioSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val quickPromptChips = listOf(
    "भविष्य जानें" to "मेरा आज का भविष्य और राशिफल बताओ",
    "स्क्रीन पढ़ो" to "मेरे स्क्रीन पर क्या लिखा है? पढ़कर बताओ",
    "Clipboard AI" to "क्लिपबोर्ड पढ़कर आसान हिंदी में समझाओ",
    "Voice Robot" to "meri voice robot me change karo",
    "Music Play/Pause" to "gaana chalao ya roko",
    "Maps Rasta" to "India Gate Delhi ka rasta Maps par dikhao",
    "Settings + Scroll" to "Settings kholo aur niche scroll karo",
    "टॉर्च + आवाज़" to "टॉर्च ऑन करो और आवाज़ बढ़ाओ",
    "Kaise ho?" to "Arre Jarvis, kaise ho? Aaj mood kaisa hai?"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JarvisHudScreen(
    state: JarvisUiState,
    voiceDialogFallbackTrigger: SharedFlow<VoiceLanguage>,
    onStartListening: () -> Unit,
    onVoiceDialogCancelled: () -> Unit,
    onStopListening: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSubmitQuery: (String) -> Unit,
    onAnalyzePhoto: (Bitmap, String) -> Unit,
    onPredictFuture: (String, ZodiacSign, String, FutureFocusArea, String) -> Unit,
    onScanPalmFuture: (Bitmap, String) -> Unit,
    onClearFutureError: () -> Unit,
    onSelectLanguage: (VoiceLanguage) -> Unit,
    onSelectModelTier: (JarvisAiModelTier) -> Unit,
    onSelectPersona: (JarvisPersona) -> Unit,
    onSelectVoiceProfile: (VoiceProfile) -> Unit,
    onCustomVoiceChange: (Float, Float, Boolean) -> Unit,
    onPreviewVoice: (VoiceProfile) -> Unit,
    onSelectHologramMode: (Hologram3DMode) -> Unit,
    onSelectHudTheme: (HudColorTheme) -> Unit,
    onToggleAutoSpeakReads: (Boolean) -> Unit,
    onReadAndSpeakText: (String) -> Unit,
    onRunRoutine: (SuperRoutine) -> Unit,
    onToggleTts: () -> Unit,
    onToggleLiveTalk: (Boolean) -> Unit,
    onReadScreen: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onDismissAccessibilityPrompt: () -> Unit,
    onClearHistory: () -> Unit,
    onSpeakMessage: (String) -> Unit,
    onCopyMessage: (String) -> Unit,
    onShareMessage: (String) -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiScope = rememberCoroutineScope()
    var inputText by rememberSaveable { mutableStateOf("") }
    var micPermissionDenied by rememberSaveable { mutableStateOf(false) }
    var micPermanentlyDenied by rememberSaveable { mutableStateOf(false) }
    var pendingLiveTalkAfterPermission by rememberSaveable { mutableStateOf(false) }
    var isVoiceDialogOpen by remember { mutableStateOf(false) }
    var noSpeechAppMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var showSuperBrainSheet by rememberSaveable { mutableStateOf(false) }
    var showFutureOracleSheet by rememberSaveable { mutableStateOf(false) }
    var showApkSheet by rememberSaveable { mutableStateOf(false) }
    var pendingPalmUserName by rememberSaveable { mutableStateOf("") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val questionSnapshot = inputText.trim()
            if (questionSnapshot.isNotEmpty()) {
                inputText = ""
            }
            uiScope.launch {
                val bitmap = withContext(Dispatchers.IO) {
                    decodeScaledBitmap(context, uri, maxDimension = 1280)
                }
                if (bitmap != null) {
                    onAnalyzePhoto(bitmap, questionSnapshot)
                } else {
                    noSpeechAppMessage = "Could not load selected photo. Please try another image."
                }
            }
        }
    }

    val palmPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val userNameSnapshot = pendingPalmUserName
            uiScope.launch {
                val bitmap = withContext(Dispatchers.IO) {
                    decodeScaledBitmap(context, uri, maxDimension = 1280)
                }
                if (bitmap != null) {
                    showFutureOracleSheet = false
                    onScanPalmFuture(bitmap, userNameSnapshot)
                } else {
                    noSpeechAppMessage = "Could not load selected palm/photo image. Please try again."
                }
            }
        }
    }

    val voiceDialogLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isVoiceDialogOpen = false
        if (result.resultCode == Activity.RESULT_OK) {
            val text = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (text.isNotEmpty()) {
                onSubmitQuery(text)
            } else {
                onVoiceDialogCancelled()
            }
        } else {
            onVoiceDialogCancelled()
        }
    }

    LaunchedEffect(voiceDialogFallbackTrigger) {
        voiceDialogFallbackTrigger.collect { language ->
            if (isVoiceDialogOpen) return@collect
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "J.A.R.V.I.S. Voice Link (${language.displayLabel})")
            }
            val resolved = intent.resolveActivity(context.packageManager)
            if (resolved != null) {
                noSpeechAppMessage = null
                onDismissError()
                isVoiceDialogOpen = true
                voiceDialogLauncher.launch(intent)
            } else {
                onVoiceDialogCancelled()
                noSpeechAppMessage =
                    "Voice input unavailable on this device. Type directives below or tap quick chips."
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionDenied = false
            micPermanentlyDenied = false
            if (pendingLiveTalkAfterPermission) {
                pendingLiveTalkAfterPermission = false
                onToggleLiveTalk(true)
            } else {
                onStartListening()
            }
        } else {
            pendingLiveTalkAfterPermission = false
            micPermissionDenied = true
            val activity = context.findActivity()
            micPermanentlyDenied = activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO)
            if (state.settings.liveTalkEnabled) {
                onToggleLiveTalk(false)
            }
        }
    }

    fun requestOrRunVoice(enableLiveTalk: Boolean) {
        noSpeechAppMessage = null
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            micPermissionDenied = false
            micPermanentlyDenied = false
            if (enableLiveTalk) {
                onToggleLiveTalk(!state.settings.liveTalkEnabled)
            } else {
                onStartListening()
            }
        } else if (micPermissionDenied) {
            // Do not repeatedly pop up Android permission dialogs after denial; user can use banner or type.
            if (enableLiveTalk && state.settings.liveTalkEnabled) {
                onToggleLiveTalk(false)
            }
            noSpeechAppMessage = "Mic access is off — tap Enable Mic above or type your command below."
        } else {
            pendingLiveTalkAfterPermission = enableLiveTalk
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun handleCoreTap() {
        when (state.status) {
            JarvisStatus.LISTENING -> onStopListening()
            JarvisStatus.SPEAKING -> onStopSpeaking()
            JarvisStatus.THINKING -> Unit
            JarvisStatus.STANDBY -> requestOrRunVoice(enableLiveTalk = false)
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(state.messages.size, state.streamingReply) {
        val totalItems = state.messages.size + if (state.streamingReply.isNotEmpty()) 1 else 0
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceContainerLow,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        StarkVisorBackdrop(
            status = state.status,
            modifier = Modifier.fillMaxSize()
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .imePadding()
        ) {
            StarkCompassTelemetryBar(
                status = state.status,
                modelBadge = state.settings.aiModelTier.shortBadge,
                modifier = Modifier.padding(top = 4.dp)
            )

            HudTelemetryHeader(
                state = state,
                onSelectLanguage = onSelectLanguage,
                onOpenSuperBrain = { showSuperBrainSheet = true },
                onOpenFutureOracle = { showFutureOracleSheet = true },
                onCycle3DMode = {
                    val modes = Hologram3DMode.entries
                    val next = modes[(modes.indexOf(state.settings.hologramMode) + 1) % modes.size]
                    onSelectHologramMode(next)
                },
                onCycleVoiceFx = {
                    val profiles = VoiceProfile.entries.filter { it != VoiceProfile.CUSTOM }
                    val idx = profiles.indexOf(state.settings.voiceProfile)
                    val next = profiles[(idx + 1) % profiles.size]
                    onSelectVoiceProfile(next)
                },
                onOpenApkExport = { showApkSheet = true },
                onToggleTts = onToggleTts,
                onToggleLiveTalk = { requestOrRunVoice(enableLiveTalk = true) },
                onReadScreen = onReadScreen,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                onClearHistory = onClearHistory
            )

            AnimatedVisibility(visible = state.showAccessibilityPrompt && !state.telemetry.accessibilityEnabled) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccessibilityNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.accessibility_rationale),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onOpenAccessibilitySettings,
                            modifier = Modifier.testTag("enable_accessibility_button")
                        ) {
                            Text(stringResource(R.string.enable_accessibility))
                        }
                        IconButton(onClick = onDismissAccessibilityPrompt) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss accessibility notice",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = micPermissionDenied) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.mic_permission_rationale),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                if (micPermanentlyDenied) {
                                    openAppPermissionSettings(context)
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier.testTag("grant_mic_button")
                        ) {
                            Text(
                                if (micPermanentlyDenied) "App Settings" else stringResource(R.string.grant_mic_permission)
                            )
                        }
                        IconButton(onClick = { micPermissionDenied = false }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss mic prompt",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            val bannerError = noSpeechAppMessage ?: state.errorNotice
            AnimatedVisibility(visible = !bannerError.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = bannerError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                noSpeechAppMessage = null
                                onDismissError()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss error",
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            if (state.messages.isEmpty() && state.streamingReply.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_jarvis_hud_banner_1797832066065),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .align(Alignment.TopCenter)
                            .alpha(0.18f)
                    )
                    StarkBracketBox(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 4.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "HOLOGRAM 3D PROJECTION // DRAG 360°",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            ArcReactorCore(
                                status = state.status,
                                rmsLevel = state.rmsLevel,
                                hologramMode = state.settings.hologramMode,
                                orbSize = 196.dp,
                                onClick = ::handleCoreTap
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                            ) {
                                Hologram3DMode.entries.forEach { mode ->
                                    val selected = state.settings.hologramMode == mode
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSelectHologramMode(mode) },
                                        modifier = Modifier.testTag("viewport_3d_${mode.name.lowercase()}"),
                                        shape = MaterialTheme.shapes.small,
                                        label = {
                                            Text(
                                                text = mode.shortBadge,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                                            containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.7f)
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = selected,
                                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                                            selectedBorderColor = MaterialTheme.colorScheme.primary
                                        )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            if (state.partialTranscript.isNotBlank()) {
                                Text(
                                    text = "\"${state.partialTranscript}\"",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center
                                )
                            } else {
                                Text(
                                    text = state.settings.wakeGreeting,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${state.settings.aiModelTier.shortBadge} • ${state.settings.voiceProfile.shortBadge} FX • TAP MODEL TO SPEAK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            } else {
                StarkBracketBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.88f),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ArcReactorCore(
                                status = state.status,
                                rmsLevel = state.rmsLevel,
                                hologramMode = state.settings.hologramMode,
                                orbSize = 94.dp,
                                onClick = ::handleCoreTap
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when (state.status) {
                                        JarvisStatus.LISTENING -> "VOICE LINK ACTIVE (${state.settings.voiceLanguage.shortBadge})…"
                                        JarvisStatus.THINKING -> "NEURAL CORE // ${state.settings.aiModelTier.shortBadge}…"
                                        JarvisStatus.SPEAKING -> "SYNTHESIZING // ${state.settings.persona.shortBadge}…"
                                        JarvisStatus.STANDBY -> if (state.settings.liveTalkEnabled) {
                                            "LIVE TALK ARMED // HANDS-FREE"
                                        } else {
                                            "J.A.R.V.I.S. // DRAG 3D OR TAP"
                                        }
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = state.partialTranscript.ifBlank {
                                        val controlLabel = if (state.telemetry.accessibilityEnabled) {
                                            "FULL CONTROL ON"
                                        } else {
                                            "SETUP CONTROL"
                                        }
                                        "$controlLabel • ${state.settings.hologramMode.displayName}"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.messages, key = { "${it.id}_${it.timestampMillis}" }) { msg ->
                        val matchingReport = state.latestFutureReport?.takeIf { report ->
                            msg.actionBadge?.startsWith("FUTURE_ORACLE") == true &&
                                msg.text.startsWith(report.headline)
                        }
                        HudMessageBubble(
                            message = msg,
                            futureReport = matchingReport,
                            onSpeak = { onSpeakMessage(msg.text) },
                            onCopy = { onCopyMessage(msg.text) },
                            onShare = { onShareMessage(msg.text) }
                        )
                    }
                    if (state.streamingReply.isNotEmpty()) {
                        item(key = "streaming_reply") {
                            HudMessageBubble(
                                message = ChatMessage(
                                    isUser = false,
                                    text = state.streamingReply,
                                    actionBadge = "STREAMING // ${state.settings.aiModelTier.shortBadge}"
                                ),
                                onSpeak = {},
                                onCopy = {},
                                onShare = {}
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("vision_chip_button"),
                    shape = MaterialTheme.shapes.small,
                    label = {
                        Text("OPTICAL SCAN", style = MaterialTheme.typography.labelMedium)
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.ImageSearch,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        labelColor = MaterialTheme.colorScheme.primary
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                )

                quickPromptChips.forEach { (label, prompt) ->
                    AssistChip(
                        onClick = { onSubmitQuery(prompt) },
                        shape = MaterialTheme.shapes.small,
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = state.status != JarvisStatus.THINKING,
                        modifier = Modifier.testTag("pick_vision_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ImageSearch,
                            contentDescription = stringResource(R.string.cd_pick_vision_photo),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("command_input_field"),
                        placeholder = {
                            Text(
                                text = if (state.settings.voiceLanguage == VoiceLanguage.ENGLISH) {
                                    stringResource(R.string.input_placeholder_english)
                                } else {
                                    stringResource(R.string.input_placeholder_hindi)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (inputText.isNotBlank()) {
                                    onSubmitQuery(inputText)
                                    inputText = ""
                                }
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedBorderColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    )

                    IconButton(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                onSubmitQuery(inputText)
                                inputText = ""
                            }
                        },
                        enabled = inputText.isNotBlank() && state.status != JarvisStatus.THINKING,
                        modifier = Modifier.testTag("send_command_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.cd_send_command),
                            tint = if (inputText.isNotBlank()) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }

        if (showSuperBrainSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showSuperBrainSheet = false },
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                SuperPowerStudioSheet(
                    state = state,
                    onSelectVoiceProfile = onSelectVoiceProfile,
                    onCustomVoiceChange = onCustomVoiceChange,
                    onPreviewVoice = onPreviewVoice,
                    onSelectHologramMode = onSelectHologramMode,
                    onSelectHudTheme = onSelectHudTheme,
                    onToggleAutoSpeakReads = onToggleAutoSpeakReads,
                    onReadAndSpeakText = { text ->
                        showSuperBrainSheet = false
                        onReadAndSpeakText(text)
                    },
                    onSelectModelTier = onSelectModelTier,
                    onSelectPersona = onSelectPersona,
                    onRunRoutine = { routine ->
                        showSuperBrainSheet = false
                        onRunRoutine(routine)
                    },
                    onRunPromptTemplate = { prompt ->
                        showSuperBrainSheet = false
                        onSubmitQuery(prompt)
                    }
                )
            }
        }

        if (showFutureOracleSheet) {
            val futureSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showFutureOracleSheet = false },
                sheetState = futureSheetState,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                FutureOracleSheet(
                    state = state,
                    onGenerateFuture = onPredictFuture,
                    onScanPalmFuture = { userName ->
                        pendingPalmUserName = userName
                        palmPhotoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onSpeakReport = onSpeakMessage,
                    onDismissError = onClearFutureError
                )
            }
        }

        if (showApkSheet) {
            val apkSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showApkSheet = false },
                sheetState = apkSheetState,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    ApkDownloadCard()
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun HudTelemetryHeader(
    state: JarvisUiState,
    onSelectLanguage: (VoiceLanguage) -> Unit,
    onOpenSuperBrain: () -> Unit,
    onOpenFutureOracle: () -> Unit,
    onCycle3DMode: () -> Unit,
    onCycleVoiceFx: () -> Unit,
    onOpenApkExport: () -> Unit,
    onToggleTts: () -> Unit,
    onToggleLiveTalk: () -> Unit,
    onReadScreen: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onClearHistory: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape,
                        modifier = Modifier.size(8.dp)
                    ) {}
                    Text(
                        text = "J.A.R.V.I.S. // MK-VII",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = stringResource(R.string.hud_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (state.telemetry.isCharging) {
                            Icons.Rounded.BatteryChargingFull
                        } else {
                            Icons.Rounded.BatteryStd
                        },
                        contentDescription = "Battery level",
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = "${state.telemetry.batteryPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Icon(
                        imageVector = if (state.telemetry.isOnline) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                        contentDescription = "Network status",
                        modifier = Modifier.size(14.dp),
                        tint = if (state.telemetry.isOnline) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                    if (state.telemetry.torchEnabled) {
                        Icon(
                            imageVector = Icons.Rounded.FlashlightOn,
                            contentDescription = "Flashlight active",
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleTts,
                modifier = Modifier.testTag("toggle_tts_button")
            ) {
                Icon(
                    imageVector = if (state.settings.ttsEnabled) {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeOff
                    },
                    contentDescription = stringResource(R.string.cd_toggle_tts),
                    tint = if (state.settings.ttsEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            if (state.messages.isNotEmpty()) {
                IconButton(
                    onClick = onClearHistory,
                    modifier = Modifier.testTag("clear_history_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_clear_history),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = onOpenSuperBrain,
                modifier = Modifier.testTag("super_brain_button"),
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Psychology,
                    contentDescription = "Open Super FX Studio, Voice Changer and Models",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "STARK FX // ${state.settings.aiModelTier.shortBadge}",
                    style = MaterialTheme.typography.labelMedium
                )
            }

            FilledTonalButton(
                onClick = onOpenFutureOracle,
                modifier = Modifier.testTag("hud_future_oracle_button"),
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.secondary
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Open Future Oracle and Bhavishyavani",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "FUTURE ORACLE",
                    style = MaterialTheme.typography.labelMedium
                )
            }

            FilledTonalButton(
                onClick = onCycle3DMode,
                modifier = Modifier.testTag("hud_3d_mode_button"),
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.primary
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.ViewInAr,
                    contentDescription = "Switch 3D Hologram model",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = state.settings.hologramMode.shortBadge,
                    style = MaterialTheme.typography.labelMedium
                )
            }

            FilledTonalButton(
                onClick = onCycleVoiceFx,
                modifier = Modifier.testTag("hud_voice_fx_button"),
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.secondary
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.RecordVoiceOver,
                    contentDescription = "Switch Voice Changer effect",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "VOICE: ${state.settings.voiceProfile.shortBadge}",
                    style = MaterialTheme.typography.labelMedium
                )
            }

            FilledTonalButton(
                onClick = onOpenApkExport,
                modifier = Modifier.testTag("hud_get_apk_button"),
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.tertiary
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = "Download or share original Jarvis APK",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "GET APK",
                    style = MaterialTheme.typography.labelMedium
                )
            }

            FilledTonalButton(
                onClick = onToggleLiveTalk,
                modifier = Modifier.testTag("live_talk_button"),
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (state.settings.liveTalkEnabled) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    contentColor = if (state.settings.liveTalkEnabled) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                ),
                border = BorderStroke(
                    1.dp,
                    if (state.settings.liveTalkEnabled) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = stringResource(R.string.cd_toggle_live_talk),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (state.settings.liveTalkEnabled) "LIVE ON" else "LIVE TALK",
                    style = MaterialTheme.typography.labelMedium
                )
            }

            FilledTonalButton(
                onClick = onReadScreen,
                modifier = Modifier.testTag("read_screen_button"),
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.secondary
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Visibility,
                    contentDescription = stringResource(R.string.cd_read_screen),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "READ SCREEN",
                    style = MaterialTheme.typography.labelMedium
                )
            }

            FilledTonalButton(
                onClick = onOpenAccessibilitySettings,
                modifier = Modifier.testTag("accessibility_status_button"),
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (state.telemetry.accessibilityEnabled) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    contentColor = if (state.telemetry.accessibilityEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                ),
                border = BorderStroke(
                    1.dp,
                    if (state.telemetry.accessibilityEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccessibilityNew,
                    contentDescription = "Accessibility control status",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (state.telemetry.accessibilityEnabled) "SYS LINK ON" else "SYS LINK",
                    style = MaterialTheme.typography.labelMedium
                )
            }

            VoiceLanguage.entries.forEach { lang ->
                val selected = state.settings.voiceLanguage == lang
                FilledTonalButton(
                    onClick = { onSelectLanguage(lang) },
                    modifier = Modifier.testTag("lang_${lang.name.lowercase()}"),
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        contentColor = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Text(
                        text = lang.shortBadge,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun HudMessageBubble(
    message: ChatMessage,
    futureReport: FuturePredictionReport? = null,
    onSpeak: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit
) {
    val isUser = message.isUser
    val containerColor = when {
        message.isError -> MaterialTheme.colorScheme.errorContainer
        isUser -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f)
    }
    val borderColor = when {
        message.isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
        isUser -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.outline
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 520.dp),
            color = containerColor,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (isUser) "DIRECTIVE // SIR" else "J.A.R.V.I.S. // MK-VII",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                    )
                    if (!message.actionBadge.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.extraSmall
                        ) {
                            Text(
                                text = message.actionBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (message.isError) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                if (futureReport != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    FuturePredictionCard(
                        report = futureReport,
                        onSpeakReport = onSpeak
                    )
                }
                if (message.actionBadge == "APK_EXPORT") {
                    Spacer(modifier = Modifier.height(10.dp))
                    ApkDownloadCard()
                }
                if (!isUser && !message.isError && !message.actionBadge.orEmpty().startsWith("STREAMING")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(onClick = onCopy) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy reply",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onShare) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share reply",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = onSpeak) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.cd_replay_voice),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun openAppPermissionSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}

private fun decodeScaledBitmap(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
    return try {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sampleSize = 1
        while (origW / sampleSize > maxDimension || origH / sampleSize > maxDimension) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    } catch (_: Exception) {
        null
    }
}
