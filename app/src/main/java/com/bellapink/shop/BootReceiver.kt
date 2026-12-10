package com.bellapink.shop

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val webhook = Store.getWebhook(context)
        if (webhook.isNotBlank()) {
            val ts = SimpleDateFormat("dd/MM HH:mm", Locale.US).format(Date())
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                Webhook.send(webhook, "🔄 Dispositivo reiniciou — $ts")
            }
        }
    }
}
