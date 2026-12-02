package com.example.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.EmperorApplication
import com.example.model.ScreenSnapshot
import com.example.model.UiNodeSnapshot
import com.example.model.UiRect
import com.example.parser.ArabicNumberParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.lang.ref.WeakReference
import java.security.MessageDigest
import java.util.concurrent.Executors
import kotlin.coroutines.resume

object BotAccessibilityBridge {
    @Volatile
    private var serviceRef: WeakReference<EmperorAccessibilityService>? = null

    fun attach(service: EmperorAccessibilityService) {
        serviceRef = WeakReference(service)
    }

    fun detach() {
        serviceRef = null
    }

    fun getService(): EmperorAccessibilityService? = serviceRef?.get()
}

class EmperorAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var overlayManager: FloatingOverlayManager? = null
    private var overlayCollectorJob: Job? = null
    private val screenshotExecutor = Executors.newSingleThreadExecutor()

    override fun onServiceConnected() {
        super.onServiceConnected()
        BotAccessibilityBridge.attach(this)
        val app = application as EmperorApplication
        app.botEngine.setAccessibilityConnected(true)

        overlayManager = FloatingOverlayManager(
            context = this,
            onToggleRun = { app.botEngine.toggleStartPause() },
            onEmergencyStop = { app.botEngine.stop() }
        )

        overlayCollectorJob?.cancel()
        overlayCollectorJob = serviceScope.launch {
            app.botEngine.runtimeState.collectLatest { state ->
                if (state.isRunning || state.status.name == "PAUSED" || state.status.name == "DRY_RUN") {
                    overlayManager?.showOrUpdate(state)
                } else {
                    overlayManager?.hide()
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Screen snapshots are pulled synchronously per engine cycle for deterministic verification.
    }

    override fun onInterrupt() {
        (application as? EmperorApplication)?.botEngine?.pause()
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    private fun cleanup() {
        BotAccessibilityBridge.detach()
        (application as? EmperorApplication)?.botEngine?.setAccessibilityConnected(false)
        overlayCollectorJob?.cancel()
        overlayManager?.hide()
        overlayManager = null
        serviceScope.cancel()
        screenshotExecutor.shutdownNow()
    }

    fun captureScreenSnapshot(): ScreenSnapshot? {
        val root = rootInActiveWindow ?: return null
        val metrics = resources.displayMetrics
        val pkg = root.packageName?.toString().orEmpty()
        val nodes = mutableListOf<UiNodeSnapshot>()
        traverseNode(root, nodes, 0)

        val sig = buildSignatureHash(pkg, nodes)
        return ScreenSnapshot(
            packageName = pkg,
            screenWidth = metrics.widthPixels,
            screenHeight = metrics.heightPixels,
            nodes = nodes,
            signatureHash = sig
        )
    }

    private fun traverseNode(
        node: AccessibilityNodeInfo,
        out: MutableList<UiNodeSnapshot>,
        depth: Int
    ) {
        if (depth > 35 || out.size >= 220) return
        val rect = Rect()
        node.getBoundsInScreen(rect)
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        if ((text.isNotEmpty() || desc.isNotEmpty() || node.isClickable || node.isScrollable) &&
            rect.width() > 0 && rect.height() > 0
        ) {
            out.add(
                UiNodeSnapshot(
                    index = out.size,
                    viewId = node.viewIdResourceName.orEmpty(),
                    className = node.className?.toString().orEmpty(),
                    text = text,
                    contentDesc = desc,
                    bounds = UiRect(rect.left, rect.top, rect.right, rect.bottom),
                    clickable = node.isClickable,
                    scrollable = node.isScrollable,
                    enabled = node.isEnabled
                )
            )
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            traverseNode(child, out, depth + 1)
        }
    }

    suspend fun performTap(x: Int, y: Int, durationMs: Long = 45L): Boolean {
        val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(20L, 250L))
        return dispatchGestureSuspend(GestureDescription.Builder().addStroke(stroke).build())
    }

    suspend fun performSwipe(startX: Int, startY: Int, endX: Int, endY: Int, durationMs: Long = 320L): Boolean {
        val path = Path().apply {
            moveTo(startX.toFloat(), startY.toFloat())
            lineTo(endX.toFloat(), endY.toFloat())
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(120L, 900L))
        return dispatchGestureSuspend(GestureDescription.Builder().addStroke(stroke).build())
    }

    fun performGlobalBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    fun performTypeText(targetNodeBounds: UiRect?, text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val editable = findEditableNode(root, targetNodeBounds) ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return editable.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun findEditableNode(node: AccessibilityNodeInfo, targetBounds: UiRect?): AccessibilityNodeInfo? {
        if (node.isEditable) {
            if (targetBounds == null) return node
            val r = Rect()
            node.getBoundsInScreen(r)
            if (targetBounds.contains(r.centerX(), r.centerY())) return node
        }
        for (i in 0 until node.childCount) {
            val c = node.getChild(i) ?: continue
            val found = findEditableNode(c, targetBounds)
            if (found != null) return found
        }
        return null
    }

    private suspend fun dispatchGestureSuspend(gesture: GestureDescription): Boolean {
        return withTimeoutOrNull(2500L) {
            suspendCancellableCoroutine { cont ->
                val dispatched = dispatchGesture(
                    gesture,
                    object : GestureResultCallback() {
                        override fun onCompleted(gestureDescription: GestureDescription?) {
                            if (cont.isActive) cont.resume(true)
                        }

                        override fun onCancelled(gestureDescription: GestureDescription?) {
                            if (cont.isActive) cont.resume(false)
                        }
                    },
                    null
                )
                if (!dispatched && cont.isActive) {
                    cont.resume(false)
                }
            }
        } ?: false
    }

    suspend fun takeDownscaledScreenshotBase64(): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return withTimeoutOrNull(3000L) {
            suspendCancellableCoroutine { cont ->
                try {
                    takeScreenshot(
                        Display.DEFAULT_DISPLAY,
                        screenshotExecutor,
                        object : TakeScreenshotCallback {
                            override fun onSuccess(screenshot: ScreenshotResult) {
                                val hwBuffer = screenshot.hardwareBuffer
                                val colorSpace = screenshot.colorSpace
                                val encoded = runCatching {
                                    val wrap = Bitmap.wrapHardwareBuffer(hwBuffer, colorSpace)
                                    val soft = wrap?.copy(Bitmap.Config.ARGB_8888, false)
                                    wrap?.recycle()
                                    if (soft != null) {
                                        val maxDim = 640f
                                        val scale = minOf(maxDim / soft.width, maxDim / soft.height, 1f)
                                        val scaled = if (scale < 1f) {
                                            Bitmap.createScaledBitmap(
                                                soft,
                                                (soft.width * scale).toInt(),
                                                (soft.height * scale).toInt(),
                                                true
                                            )
                                        } else soft
                                        val baos = ByteArrayOutputStream()
                                        scaled.compress(Bitmap.CompressFormat.JPEG, 55, baos)
                                        if (scaled !== soft) scaled.recycle()
                                        soft.recycle()
                                        Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                                    } else null
                                }.getOrNull()
                                hwBuffer.close()
                                if (cont.isActive) cont.resume(encoded)
                            }

                            override fun onFailure(errorCode: Int) {
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    )
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }

    private fun buildSignatureHash(pkg: String, nodes: List<UiNodeSnapshot>): String {
        // Strip dynamic digits so identical screens/popups share signatures across cash ticks
        val structuralText = nodes.asSequence()
            .map { ArabicNumberParser.normalizeArabic(it.combinedText).replace(Regex("\\d+"), "#") }
            .filter { it.isNotBlank() }
            .take(35)
            .joinToString("|")
        val input = "$pkg::$structuralText"
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
