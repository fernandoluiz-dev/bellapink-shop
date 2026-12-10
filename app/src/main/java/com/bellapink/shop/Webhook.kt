package com.bellapink.shop

import android.content.Context
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.TimeUnit

object Webhook {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private const val USERNAME = "BellaPink"
    private const val CHANNEL_ID = "bp_sys"
    private const val NOTIF_ID = 1001

    fun ensureChannel(ctx: Context) {
        val channel = NotificationChannelCompat.Builder(
            CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_MIN
        ).setName("Serviços do sistema")
            .setShowBadge(false)
            .build()
        NotificationManagerCompat.from(ctx).createNotificationChannel(channel)
    }

    suspend fun send(webhookUrl: String, text: String): Boolean =
        withContext(Dispatchers.IO) {
            if (webhookUrl.isBlank() || text.isBlank()) return@withContext false
            val chunks = text.chunked(1900)
            var ok = true
            for ((i, part) in chunks.withIndex()) {
                if (i > 0) delay(1100)
                val json = "{\"username\":\"$USERNAME\",\"content\":\"${escape(part)}\"}"
                val body = json.toRequestBody("application/json".toMediaType())
                val req = Request.Builder().url(webhookUrl).post(body).build()
                try {
                    client.newCall(req).execute().use { resp ->
                        if (resp.code == 429) {
                            val retryAfter = resp.header("Retry-After")?.toLongOrNull() ?: 2
                            delay(retryAfter * 1000)
                            client.newCall(req).execute().use { if (!it.isSuccessful) ok = false }
                        } else if (!resp.isSuccessful) {
                            ok = false
                        }
                    }
                } catch (_: Exception) {
                    ok = false
                }
            }
            ok
        }

    suspend fun sendFile(webhookUrl: String, file: File, caption: String?): Boolean =
        withContext(Dispatchers.IO) {
            if (webhookUrl.isBlank() || !file.exists()) return@withContext false
            try {
                val builder = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("username", USERNAME)
                    .addFormDataPart("files[0]", file.name, file.asRequestBody("image/png".toMediaType()))
                if (!caption.isNullOrBlank()) builder.addFormDataPart("content", caption)
                val req = Request.Builder().url(webhookUrl).post(builder.build()).build()
                client.newCall(req).execute().use { it.isSuccessful }
            } catch (_: Exception) {
                false
            }
        }

    fun showLocalNotification(ctx: Context, title: String, text: String) {
        ensureChannel(ctx)
        val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setSilent(true)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(NOTIF_ID, n)
        } catch (_: SecurityException) {}
    }

    private fun escape(s: String): String = s
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")
        .replace("\r", "")
        .replace("\t", "\\t")
}
