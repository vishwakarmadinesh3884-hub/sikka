package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ai.configureAppCheck
import com.example.data.core.JarvisUiState
import com.example.ui.commands.CommandsScreen
import com.example.ui.guide.BlueprintGuideScreen
import com.example.ui.hud.JarvisHudScreen
import com.example.ui.theme.JarvisAiTheme
import com.example.viewmodel.JarvisViewModel

private enum class JarvisTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HUD(
        titleRes = R.string.nav_hud,
        selectedIcon = Icons.Rounded.ViewInAr,
        unselectedIcon = Icons.Outlined.ViewInAr,
        testTag = "nav_tab_hud"
    ),
    COMMANDS(
        titleRes = R.string.nav_commands,
        selectedIcon = Icons.Rounded.Bolt,
        unselectedIcon = Icons.Outlined.Bolt,
        testTag = "nav_tab_commands"
    ),
    BLUEPRINT(
        titleRes = R.string.nav_blueprint,
        selectedIcon = Icons.Rounded.AutoStories,
        unselectedIcon = Icons.Outlined.AutoStories,
        testTag = "nav_tab_blueprint"
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check with launch intent before any UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            JarvisRootHost()
        }
    }
}

@Composable
private fun JarvisRootHost(
    viewModel: JarvisViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    JarvisAiTheme(darkTheme = true, hudTheme = uiState.settings.hudTheme) {
        JarvisRootApp(viewModel = viewModel, uiState = uiState)
    }
}

@Composable
private fun JarvisRootApp(
    viewModel: JarvisViewModel,
    uiState: JarvisUiState
) {
    var activeTab by rememberSaveable { mutableStateOf(JarvisTab.HUD) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshTelemetry()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        JarvisTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                modifier = Modifier.testTag(tab.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }

                    TabContent(
                        activeTab = activeTab,
                        uiState = uiState,
                        viewModel = viewModel,
                        onSwitchToHud = { activeTab = JarvisTab.HUD },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    Column {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            JarvisTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    modifier = Modifier.testTag(tab.testTag),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.titleRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.titleRes).uppercase(),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                TabContent(
                    activeTab = activeTab,
                    uiState = uiState,
                    viewModel = viewModel,
                    onSwitchToHud = { activeTab = JarvisTab.HUD },
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }
}

@Composable
private fun TabContent(
    activeTab: JarvisTab,
    uiState: JarvisUiState,
    viewModel: JarvisViewModel,
    onSwitchToHud: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (activeTab) {
        JarvisTab.HUD -> JarvisHudScreen(
            state = uiState,
            voiceDialogFallbackTrigger = viewModel.voiceDialogFallbackTrigger,
            onStartListening = viewModel::startVoiceCapture,
            onVoiceDialogCancelled = viewModel::onVoiceDialogCancelled,
            onStopListening = viewModel::stopVoiceCapture,
            onStopSpeaking = viewModel::stopSpeaking,
            onSubmitQuery = viewModel::submitQuery,
            onAnalyzePhoto = viewModel::analyzePhotoWithVision,
            onPredictFuture = viewModel::predictFuture,
            onScanPalmFuture = viewModel::analyzePalmOrPhotoFuture,
            onClearFutureError = viewModel::clearFutureError,
            onSelectLanguage = viewModel::setVoiceLanguage,
            onSelectModelTier = viewModel::setAiModelTier,
            onSelectPersona = viewModel::setPersona,
            onSelectVoiceProfile = { profile -> viewModel.setVoiceProfile(profile, speakPreview = true) },
            onCustomVoiceChange = viewModel::setCustomVoiceTuning,
            onPreviewVoice = viewModel::previewVoiceChanger,
            onSelectHologramMode = viewModel::setHologramMode,
            onSelectHudTheme = viewModel::setHudTheme,
            onToggleAutoSpeakReads = viewModel::setAutoSpeakReads,
            onReadAndSpeakText = viewModel::readAndSpeakCustomText,
            onRunRoutine = viewModel::runSuperRoutine,
            onToggleTts = viewModel::toggleTtsEnabled,
            onToggleLiveTalk = viewModel::setLiveTalkEnabled,
            onReadScreen = viewModel::readActiveScreenNow,
            onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
            onDismissAccessibilityPrompt = viewModel::dismissAccessibilityPrompt,
            onClearHistory = viewModel::clearConversation,
            onSpeakMessage = viewModel::speakText,
            onCopyMessage = { text -> viewModel.copyToClipboard(text) },
            onShareMessage = viewModel::shareText,
            onDismissError = viewModel::dismissError,
            modifier = modifier
        )
        JarvisTab.COMMANDS -> CommandsScreen(
            state = uiState,
            onRunPreset = { action, sample, param ->
                viewModel.testDirectAction(action, sample, param)
                onSwitchToHud()
            },
            onRunRoutine = { routine ->
                viewModel.runSuperRoutine(routine)
                onSwitchToHud()
            },
            onSelectModelTier = viewModel::setAiModelTier,
            onSelectPersona = viewModel::setPersona,
            onSelectVoiceProfile = { profile -> viewModel.setVoiceProfile(profile, speakPreview = true) },
            onSelectHologramMode = viewModel::setHologramMode,
            onSelectHudTheme = viewModel::setHudTheme,
            onToggleAutoSpeakReads = viewModel::setAutoSpeakReads,
            onToggleTts = viewModel::toggleTtsEnabled,
            onToggleLiveTalk = viewModel::setLiveTalkEnabled,
            onToggleFloatingOrb = viewModel::setFloatingOrbEnabled,
            onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
            onUpdateGreeting = viewModel::updateWakeGreeting,
            onBackToHud = onSwitchToHud,
            modifier = modifier
        )
        JarvisTab.BLUEPRINT -> BlueprintGuideScreen(
            onBackToHud = onSwitchToHud,
            modifier = modifier
        )
    }
}
