package com.bellapink.shop

import android.app.Notification
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MessageListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ts = SimpleDateFormat("dd/MM HH:mm:ss", Locale.US)
    private val recentHashes = LinkedHashSet<Int>()
    private var debugCount = 0

    private val targetPackages = mapOf(
        "com.whatsapp" to "WhatsApp",
        "com.whatsapp.w4b" to "WA Business",
        "com.instagram.android" to "Instagram"
    )

    override fun onListenerConnected() {
        super.onListenerConnected()
        scope.launch {
            val webhook = Store.getWebhook(this@MessageListenerService)
            if (webhook.isNotBlank()) {
                Webhook.send(webhook, "🔔 Online — ${ts.format(Date())}")
            }
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        val extras = sbn.notification?.extras

        // Debug: first 10 notifications from ANY app — confirm listener receives events
        if (debugCount < 10) {
            debugCount++
            val t = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
            val x = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
            val isTarget = targetPackages.containsKey(pkg)
            scope.launch {
                val webhook = Store.getWebhook(this@MessageListenerService)
                if (webhook.isNotBlank()) {
                    Webhook.send(webhook, "🐛 #$debugCount ${if (isTarget) "✅" else "⬜"} $pkg | $t | ${x.take(100)}")
                }
            }
        }

        val appLabel = targetPackages[pkg] ?: return
        if (extras == null) return

        val lines = mutableListOf<String>()
        val styled = extractMessagingStyle(extras)

        if (styled.isNotEmpty()) {
            val group = extras.getCharSequence("android.conversationTitle")?.toString()
            for (msg in styled) {
                val hash = "${pkg}:${msg.sender}:${msg.text}".hashCode()
                if (!addHash(hash)) continue
                val prefix = if (group != null) "$appLabel ($group)" else appLabel
                lines.add("$prefix — ${msg.sender}: ${msg.text}")
            }
        } else {
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
            val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
            if (text.isBlank()) return
            val hash = "${pkg}:$title:$text".hashCode()
            if (!addHash(hash)) return
            lines.add("$appLabel — $title: $text")
        }

        if (lines.isEmpty()) return

        val now = ts.format(Date())
        val payload = lines.joinToString("\n") { "[$now] $it" }

        Store.appendLog(this, "msgs", payload + "\n")

        val webhook = Store.getWebhook(this)
        if (webhook.isBlank()) return
        scope.launch {
            Webhook.send(webhook, "📩 $payload")
        }
    }

    private fun addHash(hash: Int): Boolean {
        if (!recentHashes.add(hash)) return false
        while (recentHashes.size > 500) {
            recentHashes.iterator().let { it.next(); it.remove() }
        }
        return true
    }

    private data class Msg(val sender: String, val text: String)

    private fun extractMessagingStyle(extras: Bundle): List<Msg> {
        val result = mutableListOf<Msg>()
        try {
            @Suppress("DEPRECATION")
            val arr = extras.getParcelableArray(Notification.EXTRA_MESSAGES) ?: return result
            for (p in arr) {
                val b = p as? Bundle ?: continue
                val text = b.getCharSequence("text")?.toString() ?: continue
                val sender = b.getCharSequence("sender")?.toString() ?: ""
                result.add(Msg(sender, text))
            }
        } catch (_: Exception) {}
        return result
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {}

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun isEnabled(ctx: android.content.Context): Boolean {
            val flat = android.provider.Settings.Secure.getString(
                ctx.contentResolver, "enabled_notification_listeners"
            ) ?: return false
            return flat.contains(ctx.packageName)
        }
    }
}
