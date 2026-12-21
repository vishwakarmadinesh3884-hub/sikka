package com.example.data.system

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.ImageView
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.core.JarvisAssistantCore
import com.example.model.JarvisStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

data class ScreenSnapshot(
    val packageName: String,
    val appLabel: String,
    val visibleLines: List<String>,
    val clickableLabels: List<String>,
    val capturedAtMillis: Long = System.currentTimeMillis()
) {
    fun toReadableSummary(maxChars: Int = 3500): String {
        val header = "Active App: $appLabel ($packageName)"
        val body = visibleLines.joinToString("\n")
        val actions = if (clickableLabels.isNotEmpty()) {
            "\nInteractive Buttons/Controls: ${clickableLabels.take(20).joinToString(", ")}"
        } else ""
        return "$header\nVisible Screen Content:\n$body$actions".take(maxChars)
    }
}

class JarvisAccessibilityService : AccessibilityService() {

    private var serviceScope: CoroutineScope? = null
    private var windowManager: WindowManager? = null
    private var floatingOrbView: ImageView? = null
    private var floatingOrbParams: WindowManager.LayoutParams? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
        windowManager = getSystemService(WINDOW_SERVICE) as? WindowManager

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        serviceScope = scope
        val core = JarvisAssistantCore.getInstance(applicationContext)
        core.refreshTelemetry()

        scope.launch {
            core.uiState.collect { state ->
                if (state.settings.floatingOrbEnabled) {
                    ensureOrbAttached(state.status)
                } else {
                    removeOrbView()
                }
            }
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        teardownService()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        teardownService()
        super.onDestroy()
    }

    private fun teardownService() {
        removeOrbView()
        serviceScope?.cancel()
        serviceScope = null
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val root = resolveActiveAppRoot() ?: return
        val pkg = root.packageName?.toString().orEmpty()
        if (pkg.isBlank()) return
        val snapshot = buildSnapshot(root, pkg)
        if (snapshot.visibleLines.isNotEmpty()) {
            _latestSnapshot.value = snapshot
            if (pkg != packageName) {
                _lastExternalSnapshot.value = snapshot
            }
        }
    }

    override fun onInterrupt() {
        // No-op
    }

    private fun resolveActiveAppRoot(): AccessibilityNodeInfo? {
        val activeRoot = rootInActiveWindow
        if (activeRoot != null && activeRoot.packageName?.toString() != packageName) {
            return activeRoot
        }
        // Scan interactive windows if rootInActiveWindow points to an overlay or is null
        val appWindow = windows.orEmpty().firstOrNull { win ->
            win.type == AccessibilityWindowInfo.TYPE_APPLICATION &&
                win.root != null &&
                win.root?.packageName?.toString() != packageName
        }
        return appWindow?.root ?: activeRoot
    }

    fun captureCurrentScreen(preferExternalIfSelf: Boolean = true): ScreenSnapshot? {
        val activeRoot = rootInActiveWindow
        val externalRoot = windows.orEmpty().firstOrNull { win ->
            win.type == AccessibilityWindowInfo.TYPE_APPLICATION &&
                win.root != null &&
                win.root?.packageName?.toString() != packageName
        }?.root

        val chosenRoot = if (preferExternalIfSelf) externalRoot ?: activeRoot else activeRoot ?: externalRoot
        if (chosenRoot != null) {
            val pkg = chosenRoot.packageName?.toString().orEmpty()
            val snap = buildSnapshot(chosenRoot, pkg)
            if (snap.visibleLines.isNotEmpty()) {
                _latestSnapshot.value = snap
                if (pkg.isNotBlank() && pkg != packageName) {
                    _lastExternalSnapshot.value = snap
                    return snap
                }
            }
            if (preferExternalIfSelf && _lastExternalSnapshot.value != null) {
                return _lastExternalSnapshot.value
            }
            if (snap.visibleLines.isNotEmpty()) {
                return snap
            }
        }
        return _lastExternalSnapshot.value ?: _latestSnapshot.value
    }

    fun executeGlobalNavigation(globalAction: Int): Boolean {
        return try {
            performGlobalAction(globalAction)
        } catch (_: Exception) {
            false
        }
    }

    fun scrollScreen(forward: Boolean): Boolean {
        val root = resolveActiveAppRoot()
        val scrollable = if (root != null) findFirstScrollable(root) else null
        if (scrollable != null) {
            val action = if (forward) {
                AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            } else {
                AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            }
            if (scrollable.performAction(action)) {
                return true
            }
        }
        // Fallback: dispatch real touch swipe gesture across the screen
        return dispatchSwipeScroll(forward)
    }

    fun clickElementByText(targetText: String): Boolean {
        val root = resolveActiveAppRoot() ?: return false
        val query = targetText.trim()
        if (query.isEmpty()) return false

        val directMatches = root.findAccessibilityNodeInfosByText(query).orEmpty()
        for (node in directMatches) {
            if (performClickOrTapNode(node)) {
                return true
            }
        }

        val lower = query.lowercase(Locale.getDefault())
        return findAndClickRecursive(root, lower, depth = 0)
    }

    fun typeTextIntoFocusedField(text: String): Boolean {
        val root = resolveActiveAppRoot() ?: rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        val target = when {
            focused != null && focused.isEditable -> focused
            else -> findFirstEditable(root, depth = 0) ?: focused
        } ?: return false

        val args = android.os.Bundle().apply {
            putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                text
            )
        }
        if (target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
            return true
        }
        return try {
            val clipboard = getSystemService(CLIPBOARD_SERVICE) as? android.content.ClipboardManager
            clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Jarvis Input", text))
            target.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        } catch (_: Exception) {
            false
        }
    }

    private fun findFirstEditable(node: AccessibilityNodeInfo, depth: Int): AccessibilityNodeInfo? {
        if (depth > 25) return null
        if (node.isEditable && node.isEnabled && node.isVisibleToUser) {
            return node
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findFirstEditable(child, depth + 1)
            if (found != null) return found
        }
        return null
    }

    private fun performClickOrTapNode(node: AccessibilityNodeInfo?): Boolean {
        var current = node
        var hops = 0
        while (current != null && hops < 8) {
            if (current.isClickable && current.isEnabled) {
                if (current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    return true
                }
            }
            current = current.parent
            hops++
        }
        // Gesture tap fallback at node bounds center
        if (node != null) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (!rect.isEmpty && rect.centerX() > 0 && rect.centerY() > 0) {
                return dispatchTapAt(rect.centerX().toFloat(), rect.centerY().toFloat())
            }
        }
        return false
    }

    private fun dispatchTapAt(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 60L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    private fun dispatchSwipeScroll(forward: Boolean): Boolean {
        val metrics = resources.displayMetrics
        val x = metrics.widthPixels * 0.5f
        val startY = if (forward) metrics.heightPixels * 0.72f else metrics.heightPixels * 0.30f
        val endY = if (forward) metrics.heightPixels * 0.28f else metrics.heightPixels * 0.72f
        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 300L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    private fun findAndClickRecursive(
        node: AccessibilityNodeInfo,
        lowerTarget: String,
        depth: Int
    ): Boolean {
        if (depth > 25) return false
        val label = (node.text?.toString() ?: node.contentDescription?.toString()).orEmpty()
        if (label.isNotBlank() && label.lowercase(Locale.getDefault()).contains(lowerTarget)) {
            if (performClickOrTapNode(node)) {
                return true
            }
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (findAndClickRecursive(child, lowerTarget, depth + 1)) {
                return true
            }
        }
        return false
    }

    private fun findFirstScrollable(node: AccessibilityNodeInfo, depth: Int = 0): AccessibilityNodeInfo? {
        if (depth > 25) return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findFirstScrollable(child, depth + 1)
            if (found != null) return found
        }
        return null
    }

    private fun buildSnapshot(root: AccessibilityNodeInfo, pkg: String): ScreenSnapshot {
        val lines = LinkedHashSet<String>()
        val clickables = LinkedHashSet<String>()
        collectTextRecursive(root, lines, clickables, depth = 0)
        return ScreenSnapshot(
            packageName = pkg,
            appLabel = resolveAppLabel(pkg),
            visibleLines = lines.take(80),
            clickableLabels = clickables.take(30)
        )
    }

    private fun collectTextRecursive(
        node: AccessibilityNodeInfo,
        lines: MutableSet<String>,
        clickables: MutableSet<String>,
        depth: Int
    ) {
        if (depth > 25 || lines.size >= 80) return
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()

        val label = text.ifBlank { desc }
        if (label.isNotBlank() && label.length <= 300) {
            lines.add(label)
            if (node.isClickable && label.length <= 60) {
                clickables.add(label)
            }
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectTextRecursive(child, lines, clickables, depth + 1)
        }
    }

    private fun resolveAppLabel(pkg: String): String {
        if (pkg.isBlank()) return "Unknown Screen"
        return try {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(pkg, 0)
            }
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            pkg
        }
    }

    private fun ensureOrbAttached(status: JarvisStatus) {
        mainHandler.post {
            val wm = windowManager ?: return@post
            val density = resources.displayMetrics.density
            val sizePx = (54 * density).toInt()

            if (floatingOrbView == null) {
                val orb = ImageView(this).apply {
                    contentDescription = "Jarvis floating voice assistant button"
                    setImageResource(android.R.drawable.ic_btn_speak_now)
                    val pad = (12 * density).toInt()
                    setPadding(pad, pad, pad, pad)
                    elevation = 10 * density
                }

                val params = WindowManager.LayoutParams(
                    sizePx,
                    sizePx,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.END
                    x = (16 * density).toInt()
                    y = (resources.displayMetrics.heightPixels * 0.42f).toInt()
                }

                var startX = 0
                var startY = 0
                var touchX = 0f
                var touchY = 0f
                var moved = false

                orb.setOnTouchListener { _, event ->
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            startX = params.x
                            startY = params.y
                            touchX = event.rawX
                            touchY = event.rawY
                            moved = false
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = (touchX - event.rawX).toInt()
                            val dy = (event.rawY - touchY).toInt()
                            if (abs(dx) > 8 || abs(dy) > 8) {
                                moved = true
                            }
                            params.x = (startX + dx).coerceAtLeast(0)
                            params.y = (startY + dy).coerceAtLeast(0)
                            try {
                                wm.updateViewLayout(orb, params)
                            } catch (_: Exception) {
                            }
                            true
                        }
                        MotionEvent.ACTION_UP -> {
                            if (!moved) {
                                handleFloatingOrbTap()
                            }
                            true
                        }
                        else -> false
                    }
                }

                try {
                    wm.addView(orb, params)
                    floatingOrbView = orb
                    floatingOrbParams = params
                } catch (_: Exception) {
                }
            }

            updateOrbVisual(status)
        }
    }

    private fun updateOrbVisual(status: JarvisStatus) {
        val orb = floatingOrbView ?: return
        val density = resources.displayMetrics.density
        val strokeColor = when (status) {
            JarvisStatus.STANDBY -> Color.parseColor("#00E5FF")
            JarvisStatus.LISTENING -> Color.parseColor("#34D399")
            JarvisStatus.THINKING -> Color.parseColor("#FFB300")
            JarvisStatus.SPEAKING -> Color.parseColor("#00E5FF")
        }
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#E60C1524"))
            setStroke((2.5f * density).toInt(), strokeColor)
        }
        orb.background = bg
        orb.setColorFilter(strokeColor)
    }

    private fun handleFloatingOrbTap() {
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic) {
            JarvisAssistantCore.getInstance(applicationContext).toggleVoiceFromOrb()
        } else {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            try {
                startActivity(intent)
            } catch (_: Exception) {
            }
        }
    }

    private fun removeOrbView() {
        mainHandler.post {
            val orb = floatingOrbView ?: return@post
            try {
                windowManager?.removeView(orb)
            } catch (_: Exception) {
            }
            floatingOrbView = null
            floatingOrbParams = null
        }
    }

    companion object {
        @Volatile
        var instance: JarvisAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _latestSnapshot = MutableStateFlow<ScreenSnapshot?>(null)
        val latestSnapshot: StateFlow<ScreenSnapshot?> = _latestSnapshot.asStateFlow()

        private val _lastExternalSnapshot = MutableStateFlow<ScreenSnapshot?>(null)
        val lastExternalSnapshot: StateFlow<ScreenSnapshot?> = _lastExternalSnapshot.asStateFlow()
    }
}
