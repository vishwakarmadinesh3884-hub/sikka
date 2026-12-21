package com.example.data.system

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.speech.SpeechRecognizer
import android.view.KeyEvent
import android.view.accessibility.AccessibilityManager
import com.example.model.ActionResult
import com.example.model.DeviceActionType
import com.example.model.DeviceTelemetry
import com.example.model.JarvisCommandStep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DeviceControlManager(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val clipboardManager =
        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    private val _torchEnabled = MutableStateFlow(false)
    val torchEnabled: StateFlow<Boolean> = _torchEnabled.asStateFlow()

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            _torchEnabled.value = enabled
        }
    }

    init {
        try {
            cameraManager?.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
        } catch (_: Exception) {
        }
    }

    fun release() {
        try {
            cameraManager?.unregisterTorchCallback(torchCallback)
        } catch (_: Exception) {
        }
    }

    fun isAccessibilityEnabledInSystem(): Boolean {
        val expectedComponent = ComponentName(context, JarvisAccessibilityService::class.java)
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        val enabledServices = am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .orEmpty()
        if (enabledServices.any { info ->
                val svcInfo = info.resolveInfo?.serviceInfo
                svcInfo != null &&
                    svcInfo.packageName == expectedComponent.packageName &&
                    svcInfo.name == expectedComponent.className
            }
        ) {
            return true
        }
        val flat = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return flat.contains(expectedComponent.flattenToString(), ignoreCase = true) ||
            flat.contains(expectedComponent.flattenToShortString(), ignoreCase = true)
    }

    fun readTelemetry(): DeviceTelemetry {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPercent = if (level >= 0 && scale > 0) {
            ((level * 100f) / scale).toInt().coerceIn(0, 100)
        } else {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 100
        }

        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val activeNetwork = connectivityManager?.activeNetwork
        val capabilities = connectivityManager?.getNetworkCapabilities(activeNetwork)
        val isOnline = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

        val speechAvailable = SpeechRecognizer.isRecognitionAvailable(context)
        val accessibilityConnected = JarvisAccessibilityService.isConnected.value &&
            JarvisAccessibilityService.instance != null
        val activeScreenApp = JarvisAccessibilityService.lastExternalSnapshot.value?.appLabel
            ?: JarvisAccessibilityService.latestSnapshot.value?.appLabel

        return DeviceTelemetry(
            batteryPercent = batteryPercent,
            isCharging = isCharging,
            isOnline = isOnline,
            torchEnabled = _torchEnabled.value,
            speechAvailable = speechAvailable,
            accessibilityEnabled = accessibilityConnected || isAccessibilityEnabledInSystem(),
            activeScreenApp = activeScreenApp
        )
    }

    fun openAccessibilitySettings(): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun captureScreenSnapshot(): ScreenSnapshot? {
        return JarvisAccessibilityService.instance?.captureCurrentScreen(preferExternalIfSelf = true)
            ?: JarvisAccessibilityService.lastExternalSnapshot.value
            ?: JarvisAccessibilityService.latestSnapshot.value
    }

    fun readClipboardText(): String? {
        return try {
            val clip = clipboardManager?.primaryClip ?: return null
            if (clip.itemCount <= 0) return null
            clip.getItemAt(0).coerceToText(context)?.toString()?.trim()?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun copyToClipboard(text: String): Boolean {
        return try {
            clipboardManager?.setPrimaryClip(ClipData.newPlainText("Jarvis", text))
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Ultra-fast zero-latency matcher for single or chained Hindi/Hinglish/English commands
     * such as "टॉर्च ऑन करो और आवाज़ बढ़ाओ" or "Settings kholo fir niche scroll karo".
     */
    fun matchInstantCommands(rawQuery: String): List<JarvisCommandStep>? {
        val segments = rawQuery
            .split(Regex("(?i)\\s*(?:,|\\band\\b|\\bthen\\b|\\baur\\b|\\bfir\\b|\\bphir\\b|और|फिर|तथा)\\s*"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (segments.isEmpty()) return null

        val matched = mutableListOf<JarvisCommandStep>()
        for (segment in segments) {
            val step = matchSingleInstantSegment(segment) ?: return null
            matched.add(step)
        }
        return matched.takeIf { it.isNotEmpty() }
    }

    private fun matchSingleInstantSegment(segment: String): JarvisCommandStep? {
        val q = segment.lowercase(Locale.getDefault()).trim()
        return when {
            (q.contains("torch") || q.contains("flashlight") || q.contains("फ्लैश") || q.contains("टॉर्च")) &&
                (q.contains("off") || q.contains("band") || q.contains("बंद") || q.contains("बन्द")) ->
                JarvisCommandStep(DeviceActionType.TORCH_OFF)

            (q.contains("torch") || q.contains("flashlight") || q.contains("फ्लैश") || q.contains("टॉर्च")) &&
                (q.contains("on") || q.contains("chalu") || q.contains("jalao") || q.contains("ऑन") || q.contains("जला") || q.contains("चालू")) ->
                JarvisCommandStep(DeviceActionType.TORCH_ON)

            q == "battery" || q == "battery status" ||
                (q.contains("बैटरी") && q.length <= 28) || (q.contains("battery") && q.length <= 28) ->
                JarvisCommandStep(DeviceActionType.BATTERY_STATUS)

            q.contains("screen padh") || q.contains("read screen") || q.contains("read my screen") ||
                q.contains("स्क्रीन पढ़") || q.contains("screen par kya") || q.contains("स्क्रीन पर क्या") ->
                JarvisCommandStep(DeviceActionType.READ_SCREEN)

            q.contains("clipboard") || q.contains("क्लिपबोर्ड") ->
                JarvisCommandStep(DeviceActionType.READ_CLIPBOARD)

            q.contains("scroll down") || q.contains("niche scroll") || q.contains("नीचे स्क्रॉल") ->
                JarvisCommandStep(DeviceActionType.SCROLL_DOWN)

            q.contains("scroll up") || q.contains("upar scroll") || q.contains("ऊपर स्क्रॉल") ->
                JarvisCommandStep(DeviceActionType.SCROLL_UP)

            q == "go home" || q == "home" || q == "home jao" || q.contains("home screen") || q.contains("होम स्क्रीन") ->
                JarvisCommandStep(DeviceActionType.GO_HOME)

            q == "back" || q == "go back" || q == "back jao" || q == "piche jao" || q.contains("पीछे जाओ") ->
                JarvisCommandStep(DeviceActionType.GO_BACK)

            q.contains("recent app") || q == "recents" || q.contains("रीसेंट") ->
                JarvisCommandStep(DeviceActionType.OPEN_RECENTS)

            q.contains("screenshot") || q.contains("स्क्रीनशॉट") ->
                JarvisCommandStep(DeviceActionType.TAKE_SCREENSHOT)

            q.contains("quick setting") || q.contains("क्विक सेटिंग") ->
                JarvisCommandStep(DeviceActionType.OPEN_QUICK_SETTINGS)

            q.contains("notification") && (q.contains("open") || q.contains("khol") || q.contains("खोल")) ->
                JarvisCommandStep(DeviceActionType.OPEN_NOTIFICATIONS)

            q.contains("volume up") || q.contains("awaz badha") || q.contains("आवाज़ बढ़ा") || q.contains("volume badha") ->
                JarvisCommandStep(DeviceActionType.VOLUME_UP)

            q.contains("volume down") || q.contains("awaz kam") || q.contains("आवाज़ कम") || q.contains("volume kam") ->
                JarvisCommandStep(DeviceActionType.VOLUME_DOWN)

            q == "mute" || q == "mute karo" || q.contains("आवाज़ बंद") ->
                JarvisCommandStep(DeviceActionType.VOLUME_MUTE)

            q == "pause" || q == "play" || q.contains("play pause") ||
                q.contains("gaana roko") || q.contains("gaana chalao") ||
                q.contains("गाना रोक") || q.contains("गाना चला") || q.contains("music pause") ->
                JarvisCommandStep(DeviceActionType.MEDIA_PLAY_PAUSE)

            q.contains("next song") || q.contains("next track") || q.contains("agla gaana") || q.contains("अगला गाना") ->
                JarvisCommandStep(DeviceActionType.MEDIA_NEXT)

            q.contains("previous song") || q.contains("prev track") || q.contains("pichla gaana") || q.contains("पिछला गाना") ->
                JarvisCommandStep(DeviceActionType.MEDIA_PREVIOUS)

            q == "camera" || q == "open camera" || q.contains("कैमरा खोल") || q.contains("camera khol") ->
                JarvisCommandStep(DeviceActionType.OPEN_CAMERA)

            (q.contains("wifi") || q.contains("wi-fi") || q.contains("वाई-फाई") || q.contains("वाईफाई")) &&
                (q.contains("open") || q.contains("setting") || q.contains("खोल") || q.contains("khol")) ->
                JarvisCommandStep(DeviceActionType.OPEN_WIFI_SETTINGS)

            (q.contains("bluetooth") || q.contains("ब्लूटूथ")) &&
                (q.contains("open") || q.contains("setting") || q.contains("खोल") || q.contains("khol")) ->
                JarvisCommandStep(DeviceActionType.OPEN_BLUETOOTH_SETTINGS)

            q == "time" || q == "what time is it" || q.contains("कितने बजे") || q.contains("क्या टाइम") || q.contains("समय क्या") ->
                JarvisCommandStep(DeviceActionType.TIME_CHECK)

            Regex("^(?:type|likho|write)\\s+(.+)$").matches(q) -> {
                val payload = segment.replace(Regex("(?i)^(?:type|likho|write)\\s+"), "").trim()
                if (payload.isNotBlank()) JarvisCommandStep(DeviceActionType.TYPE_TEXT, payload) else null
            }

            Regex("^(?:navigate|directions|maps)\\s+(?:to\\s+)?(.+)$").matches(q) -> {
                val dest = segment.replace(Regex("(?i)^(?:navigate|directions|maps)\\s+(?:to\\s+)?"), "").trim()
                if (dest.isNotBlank()) JarvisCommandStep(DeviceActionType.OPEN_MAPS_NAVIGATION, dest) else null
            }

            Regex("^(?:open|launch|start)\\s+([a-z0-9\\s]{2,24})$").matches(q) -> {
                val app = q.replace(Regex("^(?:open|launch|start)\\s+"), "").trim()
                if (app.contains("setting")) JarvisCommandStep(DeviceActionType.OPEN_SYSTEM_SETTINGS)
                else JarvisCommandStep(DeviceActionType.OPEN_APP, app)
            }

            Regex("^([\\p{L}0-9\\s]{2,24})\\s+(?:kholo|khol|chalao|chalu karo|खोलो|खोल|चलाओ)$").matches(q) -> {
                val app = q.replace(Regex("\\s+(?:kholo|khol|chalao|chalu karo|खोलो|खोल|चलाओ)$"), "")
                    .replace(Regex("(?i)\\bapp\\b|ऐप"), "")
                    .trim()
                if (app.isNotBlank() && !app.contains("स्क्रीन") && !app.contains("screen")) {
                    JarvisCommandStep(DeviceActionType.OPEN_APP, app)
                } else null
            }

            else -> null
        }
    }

    fun executeAction(action: DeviceActionType, parameter: String?, rawQuery: String): ActionResult {
        return when (action) {
            DeviceActionType.NONE,
            DeviceActionType.READ_SCREEN,
            DeviceActionType.READ_CLIPBOARD -> ActionResult(action, false, "", "")
            DeviceActionType.TORCH_ON -> toggleTorch(true)
            DeviceActionType.TORCH_OFF -> toggleTorch(false)
            DeviceActionType.BATTERY_STATUS -> {
                val t = readTelemetry()
                val chargingLabel = if (t.isCharging) "Charging" else "On Battery"
                ActionResult(
                    actionType = action,
                    executed = true,
                    badgeText = "BATTERY ${t.batteryPercent}%",
                    systemDetail = "Battery level is ${t.batteryPercent}% ($chargingLabel)."
                )
            }
            DeviceActionType.TIME_CHECK -> {
                val now = SimpleDateFormat("hh:mm a, EEE dd MMM", Locale.getDefault()).format(Date())
                ActionResult(
                    actionType = action,
                    executed = true,
                    badgeText = "CLOCK $now",
                    systemDetail = "Current system time is $now."
                )
            }
            DeviceActionType.SET_ALARM -> launchAlarm(parameter, rawQuery)
            DeviceActionType.SET_TIMER -> launchTimer(parameter, rawQuery)
            DeviceActionType.OPEN_WIFI_SETTINGS -> launchSettings(
                action = Settings.ACTION_WIFI_SETTINGS,
                badge = "WI-FI SETTINGS",
                label = "Wi-Fi settings"
            )
            DeviceActionType.OPEN_BLUETOOTH_SETTINGS -> launchSettings(
                action = Settings.ACTION_BLUETOOTH_SETTINGS,
                badge = "BLUETOOTH SETTINGS",
                label = "Bluetooth settings"
            )
            DeviceActionType.OPEN_SYSTEM_SETTINGS -> launchSettings(
                action = Settings.ACTION_SETTINGS,
                badge = "DEVICE SETTINGS",
                label = "Device settings"
            )
            DeviceActionType.DIAL_NUMBER -> launchDialer(parameter ?: rawQuery)
            DeviceActionType.WEB_SEARCH -> launchWebSearch(parameter ?: rawQuery)
            DeviceActionType.OPEN_YOUTUBE_SEARCH -> launchYouTubeSearch(parameter ?: rawQuery)
            DeviceActionType.OPEN_APP -> launchInstalledApp(parameter ?: rawQuery)
            DeviceActionType.VOLUME_UP -> adjustMediaVolume(AudioManager.ADJUST_RAISE, "VOLUME UP", "Increased media volume.")
            DeviceActionType.VOLUME_DOWN -> adjustMediaVolume(AudioManager.ADJUST_LOWER, "VOLUME DOWN", "Decreased media volume.")
            DeviceActionType.VOLUME_MUTE -> adjustMediaVolume(AudioManager.ADJUST_MUTE, "VOLUME MUTE", "Muted media audio.")
            DeviceActionType.MEDIA_PLAY_PAUSE -> sendMediaKey(
                action = action,
                keyCode = KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                badge = "MEDIA PLAY/PAUSE",
                detail = "Toggled media playback."
            )
            DeviceActionType.MEDIA_NEXT -> sendMediaKey(
                action = action,
                keyCode = KeyEvent.KEYCODE_MEDIA_NEXT,
                badge = "NEXT TRACK",
                detail = "Skipped to next track."
            )
            DeviceActionType.MEDIA_PREVIOUS -> sendMediaKey(
                action = action,
                keyCode = KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                badge = "PREVIOUS TRACK",
                detail = "Returned to previous track."
            )
            DeviceActionType.OPEN_CAMERA -> launchCameraApp()
            DeviceActionType.OPEN_MAPS_NAVIGATION -> launchMapsNavigation(parameter ?: rawQuery)
            DeviceActionType.WHATSAPP_MESSAGE -> launchWhatsAppMessage(parameter ?: rawQuery)
            DeviceActionType.SEND_EMAIL -> launchEmailComposer(parameter ?: rawQuery)
            DeviceActionType.SHARE_TEXT -> launchShareSheet(parameter ?: rawQuery)
            DeviceActionType.TYPE_TEXT -> runTypeTextAccessibility(parameter ?: rawQuery)
            DeviceActionType.GO_HOME -> runGlobalAccessibility(
                action = action,
                globalAction = AccessibilityService.GLOBAL_ACTION_HOME,
                badge = "HOME",
                detail = "Navigated to Home screen."
            )
            DeviceActionType.GO_BACK -> runGlobalAccessibility(
                action = action,
                globalAction = AccessibilityService.GLOBAL_ACTION_BACK,
                badge = "BACK",
                detail = "Navigated back."
            )
            DeviceActionType.OPEN_RECENTS -> runGlobalAccessibility(
                action = action,
                globalAction = AccessibilityService.GLOBAL_ACTION_RECENTS,
                badge = "RECENTS",
                detail = "Opened recent apps."
            )
            DeviceActionType.OPEN_NOTIFICATIONS -> runGlobalAccessibility(
                action = action,
                globalAction = AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS,
                badge = "NOTIFICATIONS",
                detail = "Opened notification shade."
            )
            DeviceActionType.OPEN_QUICK_SETTINGS -> runGlobalAccessibility(
                action = action,
                globalAction = AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS,
                badge = "QUICK SETTINGS",
                detail = "Opened quick settings."
            )
            DeviceActionType.TAKE_SCREENSHOT -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    runGlobalAccessibility(
                        action = action,
                        globalAction = AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT,
                        badge = "SCREENSHOT",
                        detail = "Captured screenshot."
                    )
                } else {
                    ActionResult(action, false, "UNSUPPORTED", "Screenshot action requires Android 9 or newer.")
                }
            }
            DeviceActionType.LOCK_SCREEN -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    runGlobalAccessibility(
                        action = action,
                        globalAction = AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN,
                        badge = "LOCK SCREEN",
                        detail = "Locked the screen."
                    )
                } else {
                    ActionResult(action, false, "UNSUPPORTED", "Lock screen action requires Android 9 or newer.")
                }
            }
            DeviceActionType.SCROLL_DOWN -> runScrollAccessibility(action, forward = true)
            DeviceActionType.SCROLL_UP -> runScrollAccessibility(action, forward = false)
            DeviceActionType.TAP_TEXT -> runTapTextAccessibility(parameter ?: rawQuery)
        }
    }

    private fun sendMediaKey(
        action: DeviceActionType,
        keyCode: Int,
        badge: String,
        detail: String
    ): ActionResult {
        val mgr = audioManager ?: return ActionResult(action, false, "AUDIO UNAVAILABLE", "AudioManager unavailable.")
        return try {
            val now = SystemClock.uptimeMillis()
            mgr.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            mgr.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
            ActionResult(action, true, badge, detail)
        } catch (e: Exception) {
            ActionResult(action, false, "MEDIA ERROR", e.localizedMessage ?: "Failed to dispatch media control.")
        }
    }

    private fun launchCameraApp(): ActionResult {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafeActivity(
            intent = intent,
            action = DeviceActionType.OPEN_CAMERA,
            badge = "CAMERA",
            detail = "Opened Camera app."
        )
    }

    private fun launchMapsNavigation(destination: String): ActionResult {
        val cleanDest = destination.trim()
        val uri = if (cleanDest.isBlank()) {
            Uri.parse("geo:0,0")
        } else {
            Uri.parse("geo:0,0?q=${Uri.encode(cleanDest)}")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafeActivity(
            intent = intent,
            action = DeviceActionType.OPEN_MAPS_NAVIGATION,
            badge = if (cleanDest.isBlank()) "MAPS" else "MAPS: $cleanDest",
            detail = if (cleanDest.isBlank()) "Opened Maps." else "Opened navigation to $cleanDest."
        )
    }

    private fun launchWhatsAppMessage(messageOrRecipient: String): ActionResult {
        val text = messageOrRecipient.trim()
        val encoded = Uri.encode(text)
        val waUrlIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://wa.me/?text=$encoded")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val shareFallbackIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            `package` = "com.whatsapp"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(shareFallbackIntent)
            ActionResult(
                DeviceActionType.WHATSAPP_MESSAGE,
                true,
                "WHATSAPP",
                "Opened WhatsApp with prepared message."
            )
        } catch (_: Exception) {
            startSafeActivity(
                intent = waUrlIntent,
                action = DeviceActionType.WHATSAPP_MESSAGE,
                badge = "WHATSAPP",
                detail = "Opened WhatsApp message composer."
            )
        }
    }

    private fun launchEmailComposer(subjectOrBody: String): ActionResult {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            putExtra(Intent.EXTRA_SUBJECT, "Message from Jarvis AI")
            putExtra(Intent.EXTRA_TEXT, subjectOrBody.trim())
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafeActivity(
            intent = intent,
            action = DeviceActionType.SEND_EMAIL,
            badge = "EMAIL COMPOSER",
            detail = "Opened email composer with draft."
        )
    }

    private fun launchShareSheet(text: String): ActionResult {
        val payload = text.trim()
        copyToClipboard(payload)
        val shareIntent = Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, payload)
            },
            "Share via Jarvis AI"
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafeActivity(
            intent = shareIntent,
            action = DeviceActionType.SHARE_TEXT,
            badge = "SHARE & COPIED",
            detail = "Copied to clipboard and opened Android Share sheet."
        )
    }

    private fun runTypeTextAccessibility(text: String): ActionResult {
        val svc = JarvisAccessibilityService.instance
            ?: return accessibilityMissingResult(DeviceActionType.TYPE_TEXT)
        val cleaned = text.trim()
        if (cleaned.isEmpty()) {
            return ActionResult(DeviceActionType.TYPE_TEXT, false, "EMPTY TEXT", "No text provided to type.")
        }
        val ok = svc.typeTextIntoFocusedField(cleaned)
        return if (ok) {
            ActionResult(
                DeviceActionType.TYPE_TEXT,
                true,
                "TYPED TEXT",
                "Typed \"$cleaned\" into active input field."
            )
        } else {
            copyToClipboard(cleaned)
            ActionResult(
                DeviceActionType.TYPE_TEXT,
                false,
                "COPIED ONLY",
                "No focused text box found on screen, so copied \"$cleaned\" to clipboard."
            )
        }
    }

    private fun runGlobalAccessibility(
        action: DeviceActionType,
        globalAction: Int,
        badge: String,
        detail: String
    ): ActionResult {
        val svc = JarvisAccessibilityService.instance
            ?: return accessibilityMissingResult(action)
        val ok = svc.executeGlobalNavigation(globalAction)
        return if (ok) {
            ActionResult(action, true, badge, detail)
        } else {
            ActionResult(action, false, "CONTROL FAILED", "System could not execute that navigation action right now.")
        }
    }

    private fun runScrollAccessibility(action: DeviceActionType, forward: Boolean): ActionResult {
        val svc = JarvisAccessibilityService.instance
            ?: return accessibilityMissingResult(action)
        val ok = svc.scrollScreen(forward)
        return if (ok) {
            ActionResult(
                action,
                true,
                if (forward) "SCROLL DOWN" else "SCROLL UP",
                if (forward) "Scrolled down on active screen." else "Scrolled up on active screen."
            )
        } else {
            ActionResult(action, false, "SCROLL UNAVAILABLE", "No scrollable area found on current screen.")
        }
    }

    private fun runTapTextAccessibility(target: String): ActionResult {
        val svc = JarvisAccessibilityService.instance
            ?: return accessibilityMissingResult(DeviceActionType.TAP_TEXT)
        val cleaned = target
            .replace(Regex("(?i)\\b(tap|click|press|open|dabao|par|pe)\\b"), "")
            .trim()
        val ok = svc.clickElementByText(cleaned.ifBlank { target })
        return if (ok) {
            ActionResult(
                DeviceActionType.TAP_TEXT,
                true,
                "TAP \"$cleaned\"",
                "Tapped \"$cleaned\" on screen."
            )
        } else {
            ActionResult(
                DeviceActionType.TAP_TEXT,
                false,
                "ELEMENT NOT FOUND",
                "Could not find clickable element matching \"$cleaned\" on screen."
            )
        }
    }

    private fun accessibilityMissingResult(action: DeviceActionType): ActionResult {
        val enabledInSettings = isAccessibilityEnabledInSystem()
        val detail = if (enabledInSettings) {
            "Jarvis Accessibility is enabled in Settings, waiting for Android to bind the service. Toggle it OFF and ON once in Accessibility Settings."
        } else {
            "Full phone control & screen reading require enabling 'Jarvis Screen & Voice Control' in Android Accessibility Settings."
        }
        return ActionResult(
            actionType = action,
            executed = false,
            badgeText = "ACCESSIBILITY REQUIRED",
            systemDetail = detail,
            requiresAccessibility = true
        )
    }

    private fun adjustMediaVolume(direction: Int, badge: String, detail: String): ActionResult {
        val mgr = audioManager ?: return ActionResult(
            DeviceActionType.VOLUME_UP,
            false,
            "AUDIO UNAVAILABLE",
            "AudioManager unavailable."
        )
        return try {
            mgr.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                direction,
                AudioManager.FLAG_SHOW_UI
            )
            val current = mgr.getStreamVolume(AudioManager.STREAM_MUSIC)
            val max = mgr.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val pct = ((current * 100f) / max).toInt()
            ActionResult(
                actionType = when (direction) {
                    AudioManager.ADJUST_RAISE -> DeviceActionType.VOLUME_UP
                    AudioManager.ADJUST_LOWER -> DeviceActionType.VOLUME_DOWN
                    else -> DeviceActionType.VOLUME_MUTE
                },
                executed = true,
                badgeText = "$badge $pct%",
                systemDetail = "$detail Media volume is now $pct%."
            )
        } catch (e: Exception) {
            ActionResult(DeviceActionType.VOLUME_UP, false, "VOLUME ERROR", e.localizedMessage ?: "Failed to adjust volume.")
        }
    }

    private fun launchInstalledApp(rawTarget: String): ActionResult {
        val normalized = normalizeAppAlias(
            rawTarget
                .replace(Regex("(?i)\\b(open|launch|start|kholo|khol|chalu|karo|app)\\b"), "")
                .trim()
        )
        if (normalized.isBlank()) {
            return ActionResult(DeviceActionType.OPEN_APP, false, "APP NAME MISSING", "Please specify which app to open.")
        }

        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val lowerQuery = normalized.lowercase(Locale.getDefault())
        val match = apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase(Locale.getDefault())
            label == lowerQuery
        } ?: apps.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase(Locale.getDefault())
            label.contains(lowerQuery) || lowerQuery.contains(label)
        }

        if (match != null) {
            val pkg = match.activityInfo.packageName
            val label = match.loadLabel(pm).toString()
            val launchIntent = pm.getLaunchIntentForPackage(pkg)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launchIntent != null) {
                return startSafeActivity(
                    intent = launchIntent,
                    action = DeviceActionType.OPEN_APP,
                    badge = "APP $label",
                    detail = "Launched $label."
                )
            }
        }

        return ActionResult(
            actionType = DeviceActionType.OPEN_APP,
            executed = false,
            badgeText = "APP NOT FOUND",
            systemDetail = "Could not find an installed app matching \"$normalized\"."
        )
    }

    private fun normalizeAppAlias(name: String): String {
        val lower = name.lowercase(Locale.getDefault())
        return when {
            lower.contains("यूट्यूब") -> "YouTube"
            lower.contains("व्हाट्सएप") || lower.contains("whatsapp") -> "WhatsApp"
            lower.contains("कैमरा") || lower.contains("camera") -> "Camera"
            lower.contains("कैलकुलेटर") || lower.contains("calculator") -> "Calculator"
            lower.contains("क्रोम") || lower.contains("chrome") -> "Chrome"
            lower.contains("सेटिंग") || lower.contains("settings") -> "Settings"
            lower.contains("कॉन्टैक्ट") || lower.contains("contacts") -> "Contacts"
            lower.contains("मैप्स") || lower.contains("maps") -> "Maps"
            lower.contains("मैसेज") || lower.contains("messages") -> "Messages"
            lower.contains("फोन") || lower.contains("dialer") -> "Phone"
            lower.contains("स्पॉटिफाई") || lower.contains("spotify") -> "Spotify"
            lower.contains("इंस्टाग्राम") || lower.contains("instagram") -> "Instagram"
            else -> name
        }
    }

    private fun toggleTorch(enable: Boolean): ActionResult {
        val mgr = cameraManager
            ?: return ActionResult(
                if (enable) DeviceActionType.TORCH_ON else DeviceActionType.TORCH_OFF,
                false,
                "TORCH UNAVAILABLE",
                "Camera service is unavailable on this device."
            )
        return try {
            val flashCameraId = mgr.cameraIdList.firstOrNull { id ->
                mgr.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (flashCameraId != null) {
                mgr.setTorchMode(flashCameraId, enable)
                _torchEnabled.value = enable
                ActionResult(
                    actionType = if (enable) DeviceActionType.TORCH_ON else DeviceActionType.TORCH_OFF,
                    executed = true,
                    badgeText = if (enable) "FLASHLIGHT ON" else "FLASHLIGHT OFF",
                    systemDetail = if (enable) "Flashlight turned ON." else "Flashlight turned OFF."
                )
            } else {
                ActionResult(
                    actionType = if (enable) DeviceActionType.TORCH_ON else DeviceActionType.TORCH_OFF,
                    executed = false,
                    badgeText = "NO FLASH",
                    systemDetail = "No camera flash hardware detected on this device/emulator."
                )
            }
        } catch (e: Exception) {
            ActionResult(
                actionType = if (enable) DeviceActionType.TORCH_ON else DeviceActionType.TORCH_OFF,
                executed = false,
                badgeText = "FLASH ERROR",
                systemDetail = e.localizedMessage ?: "Unable to toggle flashlight."
            )
        }
    }

    private fun launchAlarm(parameter: String?, rawQuery: String): ActionResult {
        val (hour, minute) = parseTimeOrDefault(parameter ?: rawQuery)
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, "Jarvis Alarm")
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafeActivity(
            intent = intent,
            action = DeviceActionType.SET_ALARM,
            badge = String.format(Locale.US, "ALARM %02d:%02d", hour, minute),
            detail = String.format(Locale.US, "Opened Alarm setup for %02d:%02d.", hour, minute)
        )
    }

    private fun launchTimer(parameter: String?, rawQuery: String): ActionResult {
        val seconds = parseDurationSeconds(parameter ?: rawQuery)
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, "Jarvis Timer")
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val mins = seconds / 60
        val label = if (mins > 0) "${mins}m" else "${seconds}s"
        return startSafeActivity(
            intent = intent,
            action = DeviceActionType.SET_TIMER,
            badge = "TIMER $label",
            detail = "Opened Timer setup for $label."
        )
    }

    private fun launchSettings(action: String, badge: String, label: String): ActionResult {
        val intent = Intent(action).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafeActivity(
            intent = intent,
            action = when (action) {
                Settings.ACTION_WIFI_SETTINGS -> DeviceActionType.OPEN_WIFI_SETTINGS
                Settings.ACTION_BLUETOOTH_SETTINGS -> DeviceActionType.OPEN_BLUETOOTH_SETTINGS
                else -> DeviceActionType.OPEN_SYSTEM_SETTINGS
            },
            badge = badge,
            detail = "Opened $label."
        )
    }

    private fun launchDialer(input: String): ActionResult {
        val digits = input.filter { it.isDigit() || it == '+' }
        val uri = if (digits.isNotBlank()) Uri.parse("tel:$digits") else Uri.parse("tel:")
        val intent = Intent(Intent.ACTION_DIAL, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafeActivity(
            intent = intent,
            action = DeviceActionType.DIAL_NUMBER,
            badge = if (digits.isNotBlank()) "DIAL $digits" else "OPEN DIALER",
            detail = if (digits.isNotBlank()) "Opened Phone dialer for $digits." else "Opened Phone dialer."
        )
    }

    private fun launchWebSearch(query: String): ActionResult {
        val encoded = Uri.encode(query.trim())
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafeActivity(
            intent = intent,
            action = DeviceActionType.WEB_SEARCH,
            badge = "WEB SEARCH",
            detail = "Launched Google search for \"$query\"."
        )
    }

    private fun launchYouTubeSearch(query: String): ActionResult {
        val encoded = Uri.encode(query.trim())
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=$encoded")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return startSafeActivity(
            intent = intent,
            action = DeviceActionType.OPEN_YOUTUBE_SEARCH,
            badge = "YOUTUBE SEARCH",
            detail = "Opened YouTube search for \"$query\"."
        )
    }

    private fun startSafeActivity(
        intent: Intent,
        action: DeviceActionType,
        badge: String,
        detail: String
    ): ActionResult {
        return try {
            context.startActivity(intent)
            ActionResult(action, true, badge, detail)
        } catch (_: ActivityNotFoundException) {
            ActionResult(action, false, "ACTION UNAVAILABLE", "No compatible system app found for this action.")
        } catch (e: Exception) {
            ActionResult(action, false, "ACTION FAILED", e.localizedMessage ?: "Failed to launch action.")
        }
    }

    private fun parseTimeOrDefault(text: String): Pair<Int, Int> {
        val match = Regex("(\\d{1,2})[:.](\\d{2})").find(text)
        if (match != null) {
            val h = match.groupValues[1].toIntOrNull()?.coerceIn(0, 23) ?: 7
            val m = match.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
            return h to m
        }
        val singleHour = Regex("\\b(\\d{1,2})\\b").find(text)?.groupValues?.get(1)?.toIntOrNull()
        val lower = text.lowercase(Locale.US)
        val isPm = lower.contains("pm") || lower.contains("sham") || lower.contains("raat") ||
            lower.contains("शाम") || lower.contains("रात")
        val h = when {
            singleHour == null -> 7
            isPm && singleHour in 1..11 -> singleHour + 12
            else -> singleHour.coerceIn(0, 23)
        }
        return h to 0
    }

    private fun parseDurationSeconds(text: String): Int {
        val num = Regex("\\b(\\d{1,3})\\b").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: 5
        val lower = text.lowercase(Locale.US)
        return if (lower.contains("sec") || lower.contains("सेकंड")) {
            num.coerceIn(5, 3600)
        } else {
            (num * 60).coerceIn(30, 7200)
        }
    }
}
