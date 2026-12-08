package com.bellapink.shop

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Após reboot: o AccessibilityService volta sozinho (o sistema o persiste),
 * mas o token do MediaProjection morre (Android 14+ exige re-consentimento).
 * Aqui só avisamos o operador/alvo para reabrir o app e retomar a captura de tela.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        Telegram.showLocalNotification(
            context,
            "BellaPink",
            "Toque para abrir o app e continuar a configuração."
        )
    }
}
