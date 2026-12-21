package com.example.model

enum class VoiceLanguage(
    val localeTag: String,
    val displayLabel: String,
    val shortBadge: String,
    val instructionHint: String
) {
    HINDI(
        localeTag = "hi-IN",
        displayLabel = "हिन्दी (Hindi)",
        shortBadge = "HI",
        instructionHint = "Respond warmly, expressively, and naturally like a caring, smart human companion in Hindi (Devanagari script), addressing the user respectfully as 'Sir' or 'जी'."
    ),
    HINGLISH(
        localeTag = "hi-IN",
        displayLabel = "Hinglish (Mix)",
        shortBadge = "HI-EN",
        instructionHint = "Respond warmly, expressively, and naturally like a witty, caring human friend/assistant in conversational Hinglish (Hindi + English mix)."
    ),
    ENGLISH(
        localeTag = "en-IN",
        displayLabel = "English (IN)",
        shortBadge = "EN",
        instructionHint = "Respond warmly, expressively, and naturally like a witty, empathetic human companion in crisp conversational English."
    )
}

enum class JarvisAiModelTier(
    val modelId: String,
    val displayName: String,
    val shortBadge: String,
    val description: String
) {
    AUTO_HYBRID(
        modelId = "gemini-3.5-flash-lite",
        displayName = "Super Hybrid (Auto)",
        shortBadge = "AUTO",
        description = "Instant 3.5 Flash-Lite for speed + 4-Hydrogen for deep/vision tasks"
    ),
    TURBO_LITE(
        modelId = "gemini-3.5-flash-lite",
        displayName = "Turbo 3.5 Flash-Lite",
        shortBadge = "3.5 LITE",
        description = "Ultra-low latency replies & rapid command chaining"
    ),
    FLASH_38(
        modelId = "gemini-3.8-flash",
        displayName = "Flash 3.8 Neural",
        shortBadge = "3.8 FLASH",
        description = "Balanced high-accuracy reasoning and voice synthesis"
    ),
    HYDROGEN_PRO(
        modelId = "gemini-4-hydrogen",
        displayName = "Hydrogen 4 Pro",
        shortBadge = "4-HYDROGEN",
        description = "Flagship intelligence for complex logic, coding & vision"
    ),
    SUPER_BRAIN(
        modelId = "gemini-4-hydrogen",
        displayName = "Super Brain (Deep)",
        shortBadge = "SUPER IQ",
        description = "Deep multi-step thinking with Gemini 4 Hydrogen (Medium Thinking)"
    )
}

enum class JarvisPersona(
    val displayName: String,
    val shortBadge: String,
    val promptTrait: String
) {
    FRIENDLY_YAAR(
        displayName = "Friendly Yaar",
        shortBadge = "YAAR",
        promptTrait = "Act like an energetic, loyal, emotionally warm Indian best friend who talks naturally and gets things done."
    ),
    STARK_JARVIS(
        displayName = "Stark J.A.R.V.I.S.",
        shortBadge = "STARK",
        promptTrait = "Act like Tony Stark's iconic J.A.R.V.I.S.—razor-sharp, witty, composed, loyal, and slightly playful."
    ),
    DESI_COACH(
        displayName = "Motivational Guru",
        shortBadge = "COACH",
        promptTrait = "Act like an inspiring, high-energy mentor who encourages the user warmly and boosts productivity."
    ),
    TECH_ARCHITECT(
        displayName = "Tech Genius",
        shortBadge = "CODER",
        promptTrait = "Act like a brilliant senior systems & AI engineer who explains clearly with clever analogies."
    )
}

enum class JarvisStatus {
    STANDBY,
    LISTENING,
    THINKING,
    SPEAKING
}

enum class DeviceActionType {
    NONE,
    TORCH_ON,
    TORCH_OFF,
    SET_ALARM,
    SET_TIMER,
    OPEN_WIFI_SETTINGS,
    OPEN_BLUETOOTH_SETTINGS,
    OPEN_SYSTEM_SETTINGS,
    BATTERY_STATUS,
    DIAL_NUMBER,
    WEB_SEARCH,
    OPEN_YOUTUBE_SEARCH,
    TIME_CHECK,
    OPEN_APP,
    VOLUME_UP,
    VOLUME_DOWN,
    VOLUME_MUTE,
    MEDIA_PLAY_PAUSE,
    MEDIA_NEXT,
    MEDIA_PREVIOUS,
    OPEN_CAMERA,
    OPEN_MAPS_NAVIGATION,
    WHATSAPP_MESSAGE,
    SEND_EMAIL,
    SHARE_TEXT,
    READ_CLIPBOARD,
    TYPE_TEXT,
    GO_HOME,
    GO_BACK,
    OPEN_RECENTS,
    OPEN_NOTIFICATIONS,
    OPEN_QUICK_SETTINGS,
    SCROLL_DOWN,
    SCROLL_UP,
    TAP_TEXT,
    TAKE_SCREENSHOT,
    LOCK_SCREEN,
    READ_SCREEN
}

data class JarvisCommandStep(
    val action: DeviceActionType,
    val parameter: String? = null
)

data class SuperRoutine(
    val id: String,
    val title: String,
    val subtitle: String,
    val commandPrompt: String,
    val badge: String
)

data class ActionResult(
    val actionType: DeviceActionType,
    val executed: Boolean,
    val badgeText: String,
    val systemDetail: String,
    val requiresAccessibility: Boolean = false
)

data class ChatMessage(
    val id: Long = System.currentTimeMillis(),
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val actionBadge: String? = null,
    val isError: Boolean = false
)

data class DeviceTelemetry(
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val isOnline: Boolean = true,
    val torchEnabled: Boolean = false,
    val speechAvailable: Boolean = true,
    val accessibilityEnabled: Boolean = false,
    val activeScreenApp: String? = null
)

data class CommandPreset(
    val id: String,
    val title: String,
    val category: String,
    val hindiCommand: String,
    val englishCommand: String,
    val actionType: DeviceActionType,
    val description: String,
    val sampleParameter: String? = null
)

data class GuideStep(
    val stepNumber: Int,
    val title: String,
    val subtitle: String,
    val summary: String,
    val hindiTip: String,
    val filePath: String,
    val codeSnippet: String
)

enum class VoiceProfile(
    val displayName: String,
    val shortBadge: String,
    val pitch: Float,
    val speechRate: Float,
    val description: String
) {
    NORMAL_JARVIS(
        displayName = "Classic Jarvis",
        shortBadge = "CLASSIC",
        pitch = 1.0f,
        speechRate = 1.04f,
        description = "Clear, natural balanced AI voice"
    ),
    DEEP_ROBOT(
        displayName = "Cyber Titan",
        shortBadge = "ROBOT",
        pitch = 0.62f,
        speechRate = 0.88f,
        description = "Deep metallic robotic bass voice"
    ),
    CHIPMUNK_FUN(
        displayName = "Chipmunk Fun",
        shortBadge = "CHIPMUNK",
        pitch = 1.65f,
        speechRate = 1.26f,
        description = "Playful high-pitched helium voice"
    ),
    HYPER_TURBO(
        displayName = "Turbo Speed",
        shortBadge = "TURBO",
        pitch = 1.12f,
        speechRate = 1.48f,
        description = "Ultra-fast briefing delivery"
    ),
    CALM_CINEMA(
        displayName = "Cinema Narrator",
        shortBadge = "CINEMA",
        pitch = 0.78f,
        speechRate = 0.84f,
        description = "Warm dramatic movie-trailer tone"
    ),
    BRIGHT_ANIME(
        displayName = "Bright Anime",
        shortBadge = "ANIME",
        pitch = 1.38f,
        speechRate = 1.12f,
        description = "Energetic youthful companion voice"
    ),
    ALIEN_DRONE(
        displayName = "Sci-Fi Alien",
        shortBadge = "ALIEN",
        pitch = 0.55f,
        speechRate = 0.76f,
        description = "Eerie deep-space sci-fi voice"
    ),
    CUSTOM(
        displayName = "Custom FX",
        shortBadge = "CUSTOM",
        pitch = 1.0f,
        speechRate = 1.0f,
        description = "Your custom pitch & speed sliders"
    )
}

enum class Hologram3DMode(
    val displayName: String,
    val shortBadge: String,
    val description: String
) {
    STARK_HELMET_3D(
        displayName = "Mark-VII 3D Helmet",
        shortBadge = "3D HELMET",
        description = "Interactive 360° 3D Tony Stark Mark-VII holographic helmet mesh"
    ),
    ARC_REACTOR_3D(
        displayName = "3D Arc Reactor",
        shortBadge = "3D REACTOR",
        description = "3D extruded Mark-VI palladium coils & triangular core"
    ),
    GYRO_SPHERE(
        displayName = "3D Gyro Sphere",
        shortBadge = "3D GYRO",
        description = "Multi-axis 3D tilted wireframe globe & orbital rings"
    ),
    QUANTUM_VORTEX(
        displayName = "Quantum Vortex",
        shortBadge = "VORTEX",
        description = "3D spiraling helix rings & deep orbital particles"
    ),
    CYBER_PRISM(
        displayName = "Cyber Prism",
        shortBadge = "PRISM",
        description = "Rotating 3D holographic diamond & hex lattice"
    ),
    PULSE_WAVE(
        displayName = "3D Pulse Wave",
        shortBadge = "WAVE",
        description = "Audio-reactive 3D spectrum halo & shockwaves"
    )
}

enum class HudColorTheme(
    val displayName: String,
    val shortBadge: String
) {
    CYBER_CYAN("Cyber Cyan", "CYAN"),
    STARK_GOLD("Stark Gold", "GOLD"),
    QUANTUM_VIOLET("Quantum Violet", "VIOLET"),
    MATRIX_MINT("Matrix Mint", "MINT")
}

enum class ZodiacSign(
    val displayName: String,
    val hindiName: String,
    val symbol: String
) {
    AUTO("Auto / By Name", "नाम अनुसार", "✦"),
    ARIES("Aries (Mesh)", "मेष", "♈"),
    TAURUS("Taurus (Vrishabh)", "वृषभ", "♉"),
    GEMINI("Gemini (Mithun)", "मिथुन", "♊"),
    CANCER("Cancer (Kark)", "कर्क", "♋"),
    LEO("Leo (Singh)", "सिंह", "♌"),
    VIRGO("Virgo (Kanya)", "कन्या", "♍"),
    LIBRA("Libra (Tula)", "तुला", "♎"),
    SCORPIO("Scorpio (Vrishchik)", "वृश्चिक", "♏"),
    SAGITTARIUS("Sagittarius (Dhanu)", "धनु", "♐"),
    CAPRICORN("Capricorn (Makar)", "मकर", "♑"),
    AQUARIUS("Aquarius (Kumbh)", "कुंभ", "♒"),
    PISCES("Pisces (Meen)", "मीन", "♓")
}

enum class FutureFocusArea(
    val displayName: String,
    val shortBadge: String
) {
    TODAY_LUCK("Today's Rashifal", "TODAY"),
    CAREER_WEALTH("Career & Money", "CAREER"),
    LOVE_SOCIAL("Love & Relations", "LOVE"),
    HEALTH_ENERGY("Health & Mind", "HEALTH"),
    YEAR_AHEAD("2026–2027 Ahead", "YEAR"),
    CUSTOM_QUESTION("Ask Destiny", "ASK")
}

data class FuturePredictionReport(
    val id: Long = System.currentTimeMillis(),
    val userName: String,
    val zodiacLabel: String,
    val focusLabel: String,
    val timeframe: String,
    val headline: String,
    val luckScore: Int,
    val careerForecast: String,
    val loveAndSocial: String,
    val healthAndMind: String,
    val opportunityAlert: String,
    val cautionTip: String,
    val luckyNumber: String,
    val luckyColor: String,
    val luckyTime: String,
    val spokenSummary: String
)


