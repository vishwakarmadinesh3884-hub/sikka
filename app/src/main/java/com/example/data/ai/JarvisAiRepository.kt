package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.system.ScreenSnapshot
import com.example.model.DeviceActionType
import com.example.model.FutureFocusArea
import com.example.model.FuturePredictionReport
import com.example.model.JarvisAiModelTier
import com.example.model.JarvisCommandStep
import com.example.model.JarvisPersona
import com.example.model.VoiceLanguage
import com.example.model.ZodiacSign
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONException
import org.json.JSONObject

private const val TAG = "JarvisAiRepo"
private const val MODEL_LITE = "gemini-3.5-flash-lite"
private const val MODEL_FLASH_38 = "gemini-3.8-flash"
private const val MODEL_HYDROGEN = "gemini-4-hydrogen"
private const val PRIMARY_TIMEOUT_MS = 22_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class JarvisRouteResult(
    val steps: List<JarvisCommandStep>,
    val needsDeepAnswer: Boolean,
    val humanReply: String
)

class JarvisAiRepository {

    private val stepSchema = Schema.obj(
        properties = mapOf(
            "action" to Schema.enumeration(
                values = DeviceActionType.entries.filter { it != DeviceActionType.NONE }.map { it.name },
                description = "Android action to execute in sequence."
            ),
            "parameter" to Schema.string(
                description = "App name for OPEN_APP, visible label for TAP_TEXT, typed text for TYPE_TEXT, destination for OPEN_MAPS_NAVIGATION, message text for WHATSAPP_MESSAGE/SHARE_TEXT/SEND_EMAIL, HH:mm for SET_ALARM, seconds for SET_TIMER, digits for DIAL_NUMBER, or search query for WEB_SEARCH/OPEN_YOUTUBE_SEARCH.",
                nullable = true
            )
        ),
        optionalProperties = listOf("parameter")
    )

    private val routerSchema = Schema.obj(
        properties = mapOf(
            "steps" to Schema.array(
                items = stepSchema,
                description = "Ordered list of 0 or more Android actions to execute sequentially. Empty array if purely conversational."
            ),
            "needsDeepAnswer" to Schema.boolean(
                description = "True ONLY if steps is empty AND the user is asking for a detailed explanation, tutorial, list, or code that needs rich streaming. False for all commands and quick human chat/greetings/reactions."
            ),
            "humanReply" to Schema.string(
                description = "Warm, natural, human-like emotional reaction and reply matching the active persona and language. Keep concise for voice."
            )
        )
    )

    private val routerSystemInstruction = content {
        text(
            """
            You are SUPER J.A.R.V.I.S., an emotionally intelligent, witty, loyal human-like AI companion on Android.
            You understand Hindi, Hinglish, and English fluently and react with natural human warmth.

            1) MULTI-COMMAND PHONE CONTROL:
            Extract one OR multiple ordered actions into "steps":
            - App & Screen: OPEN_APP, READ_SCREEN, TAP_TEXT, TYPE_TEXT ("likho / type ..."), SCROLL_DOWN, SCROLL_UP, GO_HOME, GO_BACK, OPEN_RECENTS, OPEN_NOTIFICATIONS, OPEN_QUICK_SETTINGS, TAKE_SCREENSHOT, LOCK_SCREEN
            - Hardware & Audio: TORCH_ON, TORCH_OFF, VOLUME_UP, VOLUME_DOWN, VOLUME_MUTE, BATTERY_STATUS, TIME_CHECK
            - Media Playback: MEDIA_PLAY_PAUSE ("gaana chalao/roko/pause"), MEDIA_NEXT ("next song/agla gaana"), MEDIA_PREVIOUS ("pichla gaana")
            - Apps & Utilities: OPEN_CAMERA, OPEN_MAPS_NAVIGATION ("Delhi ka rasta dikhao / navigate to ..."), WHATSAPP_MESSAGE ("WhatsApp par message bhejo ..."), SEND_EMAIL, SHARE_TEXT, READ_CLIPBOARD ("clipboard padho"), SET_ALARM, SET_TIMER, DIAL_NUMBER, WEB_SEARCH, OPEN_YOUTUBE_SEARCH, OPEN_WIFI_SETTINGS, OPEN_BLUETOOTH_SETTINGS, OPEN_SYSTEM_SETTINGS

            Example multi-command:
            "YouTube kholo, volume badhao aur Lofi songs search karo" ->
            [{"action":"OPEN_YOUTUBE_SEARCH","parameter":"Lofi songs"}, {"action":"VOLUME_UP"}]

            2) FAST HUMAN REACTION:
            For greetings, jokes, moods, or quick Q&A, set steps=[], needsDeepAnswer=false, and write a lively humanReply immediately.
            Only set needsDeepAnswer=true if steps=[] AND the user wants a detailed explanation, brainstorm, story, or coding help.
            """.trimIndent()
        )
    }

    private val chatSystemInstruction = content {
        text(
            """
            You are SUPER J.A.R.V.I.S., a brilliant, emotionally warm, witty human-like companion on Android.
            Follow the requested persona and language preference closely.
            Keep replies crisp and vivid for voice (2 to 4 natural sentences unless deep coding/detailed guide is requested).
            """.trimIndent()
        )
    }

    private fun createRouterModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = routerSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = routerSystemInstruction
        )

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = chatSystemInstruction
        )

    private val futureOracleSchema = Schema.obj(
        properties = mapOf(
            "timeframe" to Schema.string(description = "Time horizon covered, e.g. Next 24 Hours or 2026-2027."),
            "headline" to Schema.string(description = "Crisp futuristic headline summarizing the prediction."),
            "luckScore" to Schema.integer(description = "Overall cosmic probability score from 55 to 98."),
            "careerForecast" to Schema.string(description = "Career, studies, business and financial prediction (2-3 sentences)."),
            "loveAndSocial" to Schema.string(description = "Love, family, friendships and social harmony forecast (2 sentences)."),
            "healthAndMind" to Schema.string(description = "Mental clarity, energy and health guidance (1-2 sentences)."),
            "opportunityAlert" to Schema.string(description = "Key upcoming breakthrough or golden opportunity to watch for."),
            "cautionTip" to Schema.string(description = "Practical warning or mistake to avoid."),
            "luckyNumber" to Schema.string(description = "Single lucky number, e.g. 7 or 11."),
            "luckyColor" to Schema.string(description = "Lucky color name, e.g. Electric Cyan or Royal Gold."),
            "luckyTime" to Schema.string(description = "Best lucky time window, e.g. 4:30 PM - 6:15 PM."),
            "spokenSummary" to Schema.string(description = "Warm, expressive 3-4 sentence voice summary in the requested language addressing the user respectfully.")
        )
    )

    private val futureOracleInstruction = content {
        text(
            """
            You are J.A.R.V.I.S. Quantum Destiny & Vedic-Astrology AI Oracle inside Tony Stark's HUD.
            Combine uplifting Vedic astrology, numerology, and practical life/career foresight to generate personalized, insightful, positive-yet-grounded future predictions.
            Follow the requested language (Hindi Devanagari, Hinglish, or English) and persona closely.
            Keep all fields meaningful, specific to the user's sign/focus/question, and never output fatalistic or scary medical/death claims.
            """.trimIndent()
        )
    }

    private fun createFutureOracleModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = futureOracleSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = futureOracleInstruction
        )

    // Pre-built lazy models across all supported Gemini 3.x / 4.x tiers
    private val liteRouter by lazy { createRouterModel(MODEL_LITE, ThinkingLevel.MINIMAL) }
    private val flash38Router by lazy { createRouterModel(MODEL_FLASH_38, ThinkingLevel.LOW) }
    private val hydrogenRouter by lazy { createRouterModel(MODEL_HYDROGEN, ThinkingLevel.LOW) }

    private val liteChat by lazy { createChatModel(MODEL_LITE, ThinkingLevel.MINIMAL) }
    private val flash38Chat by lazy { createChatModel(MODEL_FLASH_38, ThinkingLevel.LOW) }
    private val hydrogenChatLow by lazy { createChatModel(MODEL_HYDROGEN, ThinkingLevel.LOW) }
    private val hydrogenChatMedium by lazy { createChatModel(MODEL_HYDROGEN, ThinkingLevel.MEDIUM) }

    private val hydrogenFutureOracle by lazy { createFutureOracleModel(MODEL_HYDROGEN, ThinkingLevel.LOW) }
    private val liteFutureOracle by lazy { createFutureOracleModel(MODEL_LITE, ThinkingLevel.MINIMAL) }

    private fun selectRouterPair(tier: JarvisAiModelTier): Pair<GenerativeModel, GenerativeModel> =
        when (tier) {
            JarvisAiModelTier.AUTO_HYBRID,
            JarvisAiModelTier.TURBO_LITE -> liteRouter to hydrogenRouter
            JarvisAiModelTier.FLASH_38 -> flash38Router to liteRouter
            JarvisAiModelTier.HYDROGEN_PRO,
            JarvisAiModelTier.SUPER_BRAIN -> hydrogenRouter to liteRouter
        }

    private fun selectChatPair(tier: JarvisAiModelTier): Pair<GenerativeModel, GenerativeModel> =
        when (tier) {
            JarvisAiModelTier.TURBO_LITE -> liteChat to hydrogenChatLow
            JarvisAiModelTier.FLASH_38 -> flash38Chat to liteChat
            JarvisAiModelTier.AUTO_HYBRID,
            JarvisAiModelTier.HYDROGEN_PRO -> hydrogenChatLow to liteChat
            JarvisAiModelTier.SUPER_BRAIN -> hydrogenChatMedium to liteChat
        }

    private fun selectVisionPair(tier: JarvisAiModelTier): Pair<GenerativeModel, GenerativeModel> =
        when (tier) {
            JarvisAiModelTier.TURBO_LITE -> liteChat to hydrogenChatLow
            JarvisAiModelTier.FLASH_38 -> flash38Chat to liteChat
            JarvisAiModelTier.SUPER_BRAIN -> hydrogenChatMedium to liteChat
            JarvisAiModelTier.AUTO_HYBRID,
            JarvisAiModelTier.HYDROGEN_PRO -> hydrogenChatLow to liteChat
        }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun routeAndReactFast(
        userQuery: String,
        recentContext: String,
        language: VoiceLanguage,
        persona: JarvisPersona,
        modelTier: JarvisAiModelTier
    ): JarvisRouteResult {
        val (primary, fallback) = selectRouterPair(modelTier)
        val prompt = buildString {
            appendLine("Persona: ${persona.promptTrait}")
            appendLine("Preferred response style: ${language.instructionHint}")
            if (recentContext.isNotBlank()) {
                appendLine("Recent conversation context:")
                appendLine(recentContext)
            }
            appendLine("User utterance: \"$userQuery\"")
        }

        val jsonString = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            return JarvisRouteResult(emptyList(), true, "")
        }

        return try {
            val json = JSONObject(jsonString)
            val stepsArray = json.optJSONArray("steps")
            val steps = buildList {
                if (stepsArray != null) {
                    for (i in 0 until stepsArray.length()) {
                        val obj = stepsArray.optJSONObject(i) ?: continue
                        val actionName = obj.optString("action", "")
                        val action = DeviceActionType.entries.firstOrNull {
                            it.name == actionName && it != DeviceActionType.NONE
                        } ?: continue
                        val param = obj.optString("parameter", "")
                            .takeIf { it.isNotBlank() && it != "null" }
                        add(JarvisCommandStep(action, param))
                    }
                }
            }
            val needsDeepAnswer = json.optBoolean("needsDeepAnswer", false)
            val humanReply = json.optString("humanReply", "").trim()
            JarvisRouteResult(steps, needsDeepAnswer, humanReply)
        } catch (e: Exception) {
            Log.w(TAG, "Router JSON parse fallback triggered", e)
            JarvisRouteResult(emptyList(), true, "")
        }
    }

    suspend fun streamChatReply(
        userQuery: String,
        history: List<Content>,
        language: VoiceLanguage,
        persona: JarvisPersona,
        modelTier: JarvisAiModelTier,
        onChunk: (String) -> Unit
    ): String {
        val (primary, fallback) = selectChatPair(modelTier)
        val conditionedPrompt = buildString {
            appendLine("[Persona: ${persona.promptTrait}]")
            appendLine("[Language preference: ${language.instructionHint}]")
            append(userQuery)
        }
        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = history)
            val accumulated = StringBuilder()
            chat.sendMessageStream(conditionedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    suspend fun streamScreenReading(
        snapshot: ScreenSnapshot,
        userQuestion: String,
        language: VoiceLanguage,
        persona: JarvisPersona,
        modelTier: JarvisAiModelTier,
        onChunk: (String) -> Unit
    ): String {
        val (primary, fallback) = if (modelTier == JarvisAiModelTier.AUTO_HYBRID) {
            liteChat to hydrogenChatLow
        } else {
            selectChatPair(modelTier)
        }
        val screenText = snapshot.toReadableSummary()
        val prompt = """
            [Persona: ${persona.promptTrait}]
            [Language preference: ${language.instructionHint}]
            Read or answer based on this live Android phone screen like a smart human friend.
            User request: "$userQuestion"

            Screen Data:
            $screenText

            Give a crisp, helpful spoken summary.
        """.trimIndent()

        return runWithFallback(primary, fallback) { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    suspend fun streamClipboardInsight(
        clipboardText: String,
        userQuestion: String,
        language: VoiceLanguage,
        persona: JarvisPersona,
        modelTier: JarvisAiModelTier,
        onChunk: (String) -> Unit
    ): String {
        val (primary, fallback) = selectChatPair(modelTier)
        val prompt = """
            [Persona: ${persona.promptTrait}]
            [Language preference: ${language.instructionHint}]
            The user asked about their copied clipboard text: "$userQuestion"
            Clipboard Content:
            "${clipboardText.take(3000)}"

            Summarize, explain, or translate it clearly and warmly.
        """.trimIndent()

        return runWithFallback(primary, fallback) { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    suspend fun streamVisionAnalysis(
        bitmap: Bitmap,
        userQuestion: String,
        language: VoiceLanguage,
        persona: JarvisPersona,
        modelTier: JarvisAiModelTier,
        onChunk: (String) -> Unit
    ): String {
        val (primary, fallback) = selectVisionPair(modelTier)
        val promptContent = content {
            image(bitmap)
            text(
                """
                [Persona: ${persona.promptTrait}]
                [Language preference: ${language.instructionHint}]
                Analyze this image carefully and answer the user: "$userQuestion"
                If there is text, math, code, a bill, or an object, explain it clearly like a smart human companion.
                """.trimIndent()
            )
        }
        return runWithFallback(primary, fallback) { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    suspend fun generateFuturePrediction(
        userName: String,
        zodiacSign: ZodiacSign,
        birthDetails: String,
        focusArea: FutureFocusArea,
        customQuestion: String,
        language: VoiceLanguage,
        persona: JarvisPersona,
        currentDateLabel: String
    ): FuturePredictionReport {
        val cleanName = userName.trim().ifBlank { "Sir" }
        val cleanBirth = birthDetails.trim().ifBlank { "Not specified" }
        val cleanQuestion = customQuestion.trim()
        val prompt = buildString {
            appendLine("[Persona: ${persona.promptTrait}]")
            appendLine("[Language preference: ${language.instructionHint}]")
            appendLine("Current date context: $currentDateLabel")
            appendLine("User Name: $cleanName")
            appendLine("Zodiac / Rashi: ${zodiacSign.displayName} (${zodiacSign.hindiName})")
            appendLine("Birth Details / Age: $cleanBirth")
            appendLine("Prediction Focus: ${focusArea.displayName}")
            if (cleanQuestion.isNotBlank()) {
                appendLine("Specific Question from User: \"$cleanQuestion\"")
            }
            appendLine("Generate a rich, structured, empowering future prediction report now.")
        }

        val jsonString = runWithFallback(hydrogenFutureOracle, liteFutureOracle) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Future Oracle returned an empty response.")
        }

        val cleanedJson = jsonString.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val startIdx = cleanedJson.indexOf('{')
        val endIdx = cleanedJson.lastIndexOf('}')
        val jsonPayload = if (startIdx >= 0 && endIdx > startIdx) {
            cleanedJson.substring(startIdx, endIdx + 1)
        } else {
            cleanedJson
        }

        val json = try {
            JSONObject(jsonPayload)
        } catch (e: JSONException) {
            throw IllegalStateException("Future Oracle response could not be parsed. Please try again.", e)
        }
        return FuturePredictionReport(
            userName = cleanName,
            zodiacLabel = if (zodiacSign == ZodiacSign.AUTO) cleanName else zodiacSign.displayName,
            focusLabel = focusArea.displayName,
            timeframe = json.optString("timeframe", focusArea.displayName).ifBlank { focusArea.displayName },
            headline = json.optString("headline", "Quantum Destiny Alignment").ifBlank { "Quantum Destiny Alignment" },
            luckScore = json.optInt("luckScore", 82).coerceIn(1, 100),
            careerForecast = json.optString("careerForecast", ""),
            loveAndSocial = json.optString("loveAndSocial", ""),
            healthAndMind = json.optString("healthAndMind", ""),
            opportunityAlert = json.optString("opportunityAlert", ""),
            cautionTip = json.optString("cautionTip", ""),
            luckyNumber = json.optString("luckyNumber", "7").ifBlank { "7" },
            luckyColor = json.optString("luckyColor", "Stark Cyan").ifBlank { "Stark Cyan" },
            luckyTime = json.optString("luckyTime", "4:00 PM - 6:00 PM").ifBlank { "4:00 PM - 6:00 PM" },
            spokenSummary = json.optString("spokenSummary", "")
        )
    }
}
