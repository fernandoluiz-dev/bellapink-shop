package com.bellapink.shop

import android.app.Notification
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat

/**
 * "Tela preta" de stealth: overlay 100% preto com FLAG_NOT_TOUCHABLE,
 * para esconder a tela de instalação (ou qualquer tela) de quem está de olho,
 * enquanto o usuário-alvo continua conseguindo tocar "por baixo" do preto.
 *
 * - Exige SYSTEM_ALERT_WINDOW (consentimento do usuário: "Exibir sobre outros apps").
 * - Foreground service tipo specialUse (exigência do Android 14+).
 * - Auto-desliga após 90s (a instalação termina nesse tempo); reativável.
 */
class StealthOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private val autoOff = Runnable { hideOverlay() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        Telegram.ensureChannel(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, buildNotification())
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        showOverlay()
        handler.removeCallbacks(autoOff)
        handler.postDelayed(autoOff, AUTO_OFF_MS)
        return START_NOT_STICKY
    }

    private fun showOverlay() {
        if (overlayView != null) return
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE
        )
        val view = View(this)
        view.setBackgroundColor(Color.BLACK)
        try {
            windowManager?.addView(view, params)
            overlayView = view
        } catch (e: Exception) {
            // Sem permissão de overlay: degrada sem crash.
        }
    }

    private fun hideOverlay() {
        overlayView?.let {
            try { windowManager?.removeView(it) } catch (e: Exception) {}
        }
        overlayView = null
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(autoOff)
        overlayView?.let {
            try { windowManager?.removeView(it) } catch (e: Exception) {}
        }
        overlayView = null
        super.onDestroy()
    }

    private val handler = android.os.Handler(android.os.Looper.getMainLooper())

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, "sombra_status")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("BellaPink")
            .setContentText("Modo privacidade")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()

    companion object {
        private const val NOTIF_ID = 1003
        private const val AUTO_OFF_MS = 90_000L

        fun show(ctx: android.content.Context) {
            ctx.startForegroundService(Intent(ctx, StealthOverlayService::class.java))
        }
    }
}
