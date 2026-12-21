package com.example.data.catalog

import com.example.model.CommandPreset
import com.example.model.DeviceActionType
import com.example.model.GuideStep
import com.example.model.SuperRoutine

object JarvisGuideCatalog {

    val superRoutines: List<SuperRoutine> = listOf(
        SuperRoutine(
            id = "morning_brief",
            title = "Morning Briefing",
            subtitle = "Time + Battery + Motivational greeting",
            commandPrompt = "Time batao aur meri battery kitni hai, fir mujhe ek mast motivational line bolo",
            badge = "ROUTINE • 3 IN 1"
        ),
        SuperRoutine(
            id = "creator_launch",
            title = "Creator Studio",
            subtitle = "YouTube kholo + Volume boost",
            commandPrompt = "YouTube kholo aur volume badhao",
            badge = "ROUTINE • MEDIA"
        ),
        SuperRoutine(
            id = "focus_shield",
            title = "Deep Focus Mode",
            subtitle = "Mute media + 25 min timer",
            commandPrompt = "Mute karo aur 25 minute ka timer lagao",
            badge = "ROUTINE • FOCUS"
        ),
        SuperRoutine(
            id = "night_lockdown",
            title = "Night Power-Down",
            subtitle = "Torch OFF + Volume Down + 7 AM Alarm",
            commandPrompt = "Torch band karo, volume kam karo aur subah 7 baje ka alarm lagao",
            badge = "ROUTINE • NIGHT"
        )
    )

    val commandPresets: List<CommandPreset> = listOf(
        CommandPreset(
            id = "read_screen",
            title = "Read Active Screen",
            category = "Screen Reader",
            hindiCommand = "मेरे स्क्रीन पर क्या लिखा है? पढ़कर बताओ",
            englishCommand = "Read what is on my screen",
            actionType = DeviceActionType.READ_SCREEN,
            description = "Captures visible screen text via JarvisAccessibilityService and summarizes it with Gemini + TTS."
        ),
        CommandPreset(
            id = "read_clipboard",
            title = "Clipboard AI Translator",
            category = "Super AI",
            hindiCommand = "क्लिपबोर्ड पढ़कर आसान हिंदी में समझाओ",
            englishCommand = "Read and explain my clipboard text",
            actionType = DeviceActionType.READ_CLIPBOARD,
            description = "Reads copied text from Android ClipboardManager and explains or translates it warmly."
        ),
        CommandPreset(
            id = "maps_nav",
            title = "Google Maps Navigation",
            category = "Super AI",
            hindiCommand = "India Gate Delhi ka rasta Maps par dikhao",
            englishCommand = "Navigate to nearest metro station",
            actionType = DeviceActionType.OPEN_MAPS_NAVIGATION,
            description = "Launches Google Maps turn-by-turn search directly to your spoken destination.",
            sampleParameter = "India Gate Delhi"
        ),
        CommandPreset(
            id = "whatsapp_draft",
            title = "WhatsApp Quick Message",
            category = "Super AI",
            hindiCommand = "WhatsApp par message bhejo: Main 10 minute me pahunch raha hoon",
            englishCommand = "Send WhatsApp message: On my way in 10 mins",
            actionType = DeviceActionType.WHATSAPP_MESSAGE,
            description = "Prepares your spoken Hindi/English message directly in WhatsApp composer.",
            sampleParameter = "Main 10 minute me pahunch raha hoon!"
        ),
        CommandPreset(
            id = "media_play_pause",
            title = "Music Play / Pause",
            category = "Audio",
            hindiCommand = "गाना रोको या चलाओ",
            englishCommand = "Play or pause music",
            actionType = DeviceActionType.MEDIA_PLAY_PAUSE,
            description = "Controls Spotify, YouTube Music, or active media playback using system media keys."
        ),
        CommandPreset(
            id = "media_next",
            title = "Next Track",
            category = "Audio",
            hindiCommand = "अगला गाना चलाओ",
            englishCommand = "Play next song",
            actionType = DeviceActionType.MEDIA_NEXT,
            description = "Skips immediately to the next track in your music player."
        ),
        CommandPreset(
            id = "open_camera",
            title = "Launch Camera",
            category = "Hardware",
            hindiCommand = "कैमरा खोलो",
            englishCommand = "Open camera",
            actionType = DeviceActionType.OPEN_CAMERA,
            description = "Opens your device camera app instantly for photos."
        ),
        CommandPreset(
            id = "type_text",
            title = "Voice Type Into App",
            category = "Screen Control",
            hindiCommand = "type Hello from Super Jarvis!",
            englishCommand = "Type Hello from Super Jarvis",
            actionType = DeviceActionType.TYPE_TEXT,
            description = "Types spoken words straight into any focused chat box or search bar via Accessibility.",
            sampleParameter = "Hello from Super Jarvis!"
        ),
        CommandPreset(
            id = "open_settings_app",
            title = "Open Any App",
            category = "App Control",
            hindiCommand = "Settings ऐप खोलो",
            englishCommand = "Open Settings app",
            actionType = DeviceActionType.OPEN_APP,
            description = "Resolves installed launcher apps via PackageManager <queries> and opens them by Hindi or English name.",
            sampleParameter = "Settings"
        ),
        CommandPreset(
            id = "volume_up",
            title = "Volume Up",
            category = "Audio",
            hindiCommand = "आवाज़ बढ़ाओ",
            englishCommand = "Increase volume",
            actionType = DeviceActionType.VOLUME_UP,
            description = "Adjusts STREAM_MUSIC volume with the native Android volume HUD."
        ),
        CommandPreset(
            id = "volume_down",
            title = "Volume Down",
            category = "Audio",
            hindiCommand = "आवाज़ कम करो",
            englishCommand = "Decrease volume",
            actionType = DeviceActionType.VOLUME_DOWN,
            description = "Lowers media playback volume smoothly."
        ),
        CommandPreset(
            id = "scroll_down",
            title = "Scroll Down",
            category = "Screen Control",
            hindiCommand = "नीचे स्क्रॉल करो",
            englishCommand = "Scroll down",
            actionType = DeviceActionType.SCROLL_DOWN,
            description = "Scrolls the active scrollable list/feed via AccessibilityNodeInfo.ACTION_SCROLL_FORWARD."
        ),
        CommandPreset(
            id = "go_home",
            title = "Go Home",
            category = "Screen Control",
            hindiCommand = "होम स्क्रीन पर जाओ",
            englishCommand = "Go to Home screen",
            actionType = DeviceActionType.GO_HOME,
            description = "Executes GLOBAL_ACTION_HOME across any app."
        ),
        CommandPreset(
            id = "screenshot",
            title = "Take Screenshot",
            category = "Screen Control",
            hindiCommand = "स्क्रीनशॉट लो",
            englishCommand = "Take a screenshot",
            actionType = DeviceActionType.TAKE_SCREENSHOT,
            description = "Captures an instant system screenshot via GLOBAL_ACTION_TAKE_SCREENSHOT."
        ),
        CommandPreset(
            id = "notifications",
            title = "Open Notifications",
            category = "Screen Control",
            hindiCommand = "नोटिफिकेशन खोलो",
            englishCommand = "Open notifications",
            actionType = DeviceActionType.OPEN_NOTIFICATIONS,
            description = "Expands the Android notification shade from anywhere."
        ),
        CommandPreset(
            id = "torch_on",
            title = "Flashlight On",
            category = "Hardware",
            hindiCommand = "टॉर्च ऑन करो",
            englishCommand = "Turn on flashlight",
            actionType = DeviceActionType.TORCH_ON,
            description = "Triggers CameraManager.setTorchMode(cameraId, true) with zero extra permissions."
        ),
        CommandPreset(
            id = "torch_off",
            title = "Flashlight Off",
            category = "Hardware",
            hindiCommand = "टॉर्च बंद करो",
            englishCommand = "Turn off flashlight",
            actionType = DeviceActionType.TORCH_OFF,
            description = "Disables the hardware camera LED torch instantly."
        ),
        CommandPreset(
            id = "battery",
            title = "Battery Diagnostics",
            category = "Telemetry",
            hindiCommand = "मेरी बैटरी कितनी है",
            englishCommand = "Check battery status",
            actionType = DeviceActionType.BATTERY_STATUS,
            description = "Reads live charge percentage and AC/USB charging state via BatteryManager."
        ),
        CommandPreset(
            id = "alarm",
            title = "Morning Alarm",
            category = "Productivity",
            hindiCommand = "सुबह 7 बजे का अलार्म लगाओ",
            englishCommand = "Set alarm for 7:00 AM",
            actionType = DeviceActionType.SET_ALARM,
            description = "Parses time in Hindi/Hinglish and launches AlarmClock.ACTION_SET_ALARM."
        ),
        CommandPreset(
            id = "timer",
            title = "Focus Timer",
            category = "Productivity",
            hindiCommand = "5 मिनट का टाइमर लगाओ",
            englishCommand = "Set a 5 minute timer",
            actionType = DeviceActionType.SET_TIMER,
            description = "Extracts duration in seconds and launches AlarmClock.ACTION_SET_TIMER."
        ),
        CommandPreset(
            id = "wifi",
            title = "Wi-Fi Panel",
            category = "Connectivity",
            hindiCommand = "वाई-फाई सेटिंग खोलो",
            englishCommand = "Open Wi-Fi settings",
            actionType = DeviceActionType.OPEN_WIFI_SETTINGS,
            description = "Opens Settings.ACTION_WIFI_SETTINGS safely via Activity intent."
        ),
        CommandPreset(
            id = "youtube",
            title = "YouTube Search",
            category = "Media",
            hindiCommand = "YouTube पर लता मंगेशकर चलाओ",
            englishCommand = "Search YouTube for space documentary",
            actionType = DeviceActionType.OPEN_YOUTUBE_SEARCH,
            description = "Routes spoken media query directly to YouTube search."
        )
    )

    val projectTreeLines: List<Pair<String, String>> = listOf(
        "app/src/main/AndroidManifest.xml" to "RECORD_AUDIO, SET_ALARM, AccessibilityService & <queries>",
        "res/xml/jarvis_accessibility_config.xml" to "Window content reading & gesture control flags",
        "com/example/MainActivity.kt" to "configureAppCheck(this, intent) + edge-to-edge HUD host",
        "com/example/data/ai/JarvisAiRepository.kt" to "Multi-Model Gemini Router (3.5 Lite / 3.8 Flash / 4 Hydrogen) + Vision",
        "com/example/data/voice/VoiceEngine.kt" to "SpeechRecognizer (hi-IN/en-IN) + Continuous Live Talk TTS",
        "com/example/data/system/JarvisAccessibilityService.kt" to "Screen reader, auto-typing, tap-by-text, scroll & floating orb",
        "com/example/data/system/DeviceControlManager.kt" to "App launcher, media keys, Maps, WhatsApp, clipboard, torch & telemetry",
        "com/example/data/local/JarvisChatStorage.kt" to "Room database caching local command transcripts",
        "com/example/viewmodel/JarvisViewModel.kt" to "StateFlow coordinator for Voice, Vision, Models & Phone Control",
        "com/example/ui/hud/JarvisHudScreen.kt" to "Arc Core, Model/Persona Switcher, Photo Vision & Super Routines",
        "com/example/ui/commands/CommandsScreen.kt" to "AI Model Lab, Accessibility setup & bilingual command matrix",
        "com/example/ui/guide/BlueprintGuideScreen.kt" to "Interactive 6-step architecture & code guide"
    )

    val guideSteps: List<GuideStep> = listOf(
        GuideStep(
            stepNumber = 1,
            title = "Manifest, App Queries & Accessibility Service",
            subtitle = "Play-compliant launcher discovery & screen control declaration",
            summary = "Declare INTERNET, RECORD_AUDIO, SET_ALARM, and register JarvisAccessibilityService. Use a specific <queries> filter for MAIN/LAUNCHER apps instead of QUERY_ALL_PACKAGES so Jarvis can launch installed apps cleanly.",
            hindiTip = "MAIN/LAUNCHER <queries> जोड़ने से Jarvis बिना QUERY_ALL_PACKAGES के कोई भी ऐप खोल सकता है।",
            filePath = "app/src/main/AndroidManifest.xml",
            codeSnippet = """
                <queries>
                    <intent>
                        <action android:name="android.intent.action.MAIN" />
                        <category android:name="android.intent.category.LAUNCHER" />
                    </intent>
                    <intent>
                        <action android:name="android.speech.RecognitionService" />
                    </intent>
                </queries>
            """.trimIndent()
        ),
        GuideStep(
            stepNumber = 2,
            title = "Real-Time Hands-Free Conversation Loop",
            subtitle = "Continuous hi-IN SpeechRecognizer + TTS onDone re-arm",
            summary = "Listen to TextToSpeech UtteranceProgressListener.onDone(). When Live Talk mode is enabled, wait 280ms after Jarvis finishes speaking and re-arm SpeechRecognizer(\"hi-IN\") automatically for seamless real-time back-and-forth voice chat.",
            hindiTip = "Live Talk मोड में Jarvis का जवाब खत्म होते ही माइक अपने आप दोबारा सुनने लगता है।",
            filePath = "data/core/JarvisAssistantCore.kt",
            codeSnippet = """
                voiceEngine.speechCompleted.collect {
                    if (uiState.value.settings.liveTalkEnabled && !isProcessingAi) {
                        delay(280)
                        voiceEngine.startListening(uiState.value.settings.voiceLanguage)
                    }
                }
            """.trimIndent()
        ),
        GuideStep(
            stepNumber = 3,
            title = "Multi-Model Gemini Brain & Failover",
            subtitle = "3.5 Flash-Lite, 3.8 Flash & 4 Hydrogen + ThinkingLevel",
            summary = "Let users switch between Turbo 3.5 Flash-Lite (MINIMAL thinking), Flash 3.8 (LOW), Hydrogen 4 Pro (LOW), and Super Brain (MEDIUM) while pairing every model with split-timeout automatic failover.",
            hindiTip = "Super Hybrid में तेज़ कमांड 3.5 Flash-Lite से और गहरी सोच 4 Hydrogen से चलती है।",
            filePath = "data/ai/JarvisAiRepository.kt",
            codeSnippet = """
                val hydrogen = Firebase.ai.generativeModel(
                    modelName = "gemini-4-hydrogen",
                    generationConfig = generationConfig {
                        thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
                    }
                )
            """.trimIndent()
        ),
        GuideStep(
            stepNumber = 4,
            title = "Accessibility Screen Reader & Voice Typing",
            subtitle = "Traverse rootInActiveWindow, scroll, tap, auto-type & global nav",
            summary = "Inside JarvisAccessibilityService, traverse rootInActiveWindow to collect visible text, perform ACTION_SET_TEXT on focused EditTexts, click buttons by label, and dispatch swipe gestures.",
            hindiTip = "AccessibilityService से Jarvis स्क्रीन पढ़ सकता है, स्क्रॉल, क्लिक और टाइप भी कर सकता है।",
            filePath = "data/system/JarvisAccessibilityService.kt",
            codeSnippet = """
                fun typeTextIntoFocusedField(text: String): Boolean {
                    val target = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
                    val args = Bundle().apply {
                        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
                    }
                    return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
                }
            """.trimIndent()
        ),
        GuideStep(
            stepNumber = 5,
            title = "Photo Vision Q&A (Zero Storage Permission)",
            subtitle = "Android Photo Picker + Gemini Multimodal Bitmap Analysis",
            summary = "Pick any image with ActivityResultContracts.PickVisualMedia (no storage permission needed) and stream multimodal analysis using content { image(bitmap); text(prompt) }.",
            hindiTip = "Photo Picker से बिना स्टोरेज परमिशन के किसी भी फोटो, बिल या नोट्स से सवाल पूछें।",
            filePath = "data/ai/JarvisAiRepository.kt",
            codeSnippet = """
                val promptContent = content {
                    image(bitmap)
                    text("Analyze this image and answer in Hindi/Hinglish: ${'$'}userQuestion")
                }
                model.generateContentStream(promptContent).collect { chunk -> ... }
            """.trimIndent()
        ),
        GuideStep(
            stepNumber = 6,
            title = "MVVM StateFlow Coordinator & App Check",
            subtitle = "MainActivity App Check wiring + Compose HUD",
            summary = "Call configureAppCheck(this, intent) in MainActivity.onCreate() before setContent so debug tokens and release reCAPTCHA protect Firebase AI calls. Keep ViewModel state in a single StateFlow<JarvisUiState> collected via collectAsStateWithLifecycle().",
            hindiTip = "App Check को हमेशा MainActivity.onCreate() में setContent से पहले इनिशियलाइज़ करें।",
            filePath = "MainActivity.kt",
            codeSnippet = """
                override fun onCreate(savedInstanceState: Bundle?) {
                    super.onCreate(savedInstanceState)
                    configureAppCheck(this, intent)
                    enableEdgeToEdge()
                    setContent {
                        JarvisAiTheme { JarvisRootApp() }
                    }
                }
            """.trimIndent()
        )
    )
}
