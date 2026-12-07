package com.example.domain.engine

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.AuditDao
import com.example.data.local.AuditLogEntity
import com.example.data.local.NotificationDao
import com.example.data.local.NotificationEntity
import com.example.data.local.PreferencesStore
import com.example.data.model.WhatsAppMessageItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class NotificationDispatcher(
    private val context: Context,
    private val notificationDao: NotificationDao
) {
    private val _toastEvents = MutableSharedFlow<NotificationEntity>(extraBufferCapacity = 16)
    val toastEvents: SharedFlow<NotificationEntity> = _toastEvents.asSharedFlow()

    companion object {
        const val CHANNEL_SIGNALS = "apex7_signals"
        const val CHANNEL_ALERTS = "apex7_alerts"
    }

    init {
        createChannels()
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_SIGNALS, "Trading Signals", NotificationManager.IMPORTANCE_HIGH)
            )
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ALERTS, "Risk & License Alerts", NotificationManager.IMPORTANCE_HIGH)
            )
        }
    }

    suspend fun dispatch(
        type: String,
        pair: String,
        message: String,
        tradeId: String? = null,
        isCritical: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val gmtFmt = SimpleDateFormat("HH:mm 'GMT'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("GMT")
        }
        val entity = NotificationEntity(
            id = UUID.randomUUID().toString(),
            type = type,
            pair = pair,
            timeGmt = gmtFmt.format(Date(nowMs)),
            message = message,
            tradeId = tradeId,
            isRead = false,
            createdAtMs = nowMs
        )
        notificationDao.insert(entity)
        _toastEvents.tryEmit(entity)
        postSystemNotification(entity, isCritical)
    }

    private fun postSystemNotification(item: NotificationEntity, isCritical: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val channel = if (isCritical) CHANNEL_ALERTS else CHANNEL_SIGNALS
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("${item.type} • ${item.pair}")
            .setContentText(item.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(item.message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(item.id.hashCode(), notification)
        }
    }
}

class WhatsAppDispatcher(
    private val prefs: PreferencesStore,
    private val auditDao: AuditDao,
    private val httpClient: OkHttpClient,
    scope: CoroutineScope
) {
    companion object {
        const val OWNER_WHATSAPP = "+233545877775"
        const val OWNER_WHATSAPP_DISPLAY = "+233 54 587 7775"
        const val BUY_KEY_LINK = "https://wa.me/233545877775?text=Hi%2C%20I%20want%20to%20buy%20APEX-7%20PRO%20key"
        const val RATE_LIMIT_INTERVAL_MS = 30_000L
    }

    private val queue = ArrayDeque<WhatsAppMessageItem>()
    private val _history = MutableStateFlow<List<WhatsAppMessageItem>>(emptyList())
    val history: StateFlow<List<WhatsAppMessageItem>> = _history.asStateFlow()

    private val _connectionStatus = MutableStateFlow("WhatsApp not connected - You will only get App Notifications")
    val connectionStatus: StateFlow<String> = _connectionStatus.asStateFlow()

    private var lastSentMs: Long = 0L

    init {
        scope.launch(Dispatchers.IO) {
            while (true) {
                processNextIfDue()
                delay(1_000L)
            }
        }
    }

    suspend fun refreshConnectionStatus() {
        val snap = prefs.getSnapshot()
        _connectionStatus.value = if (snap.waToken.isNotBlank() && snap.waPhoneId.isNotBlank()) {
            "WhatsApp Cloud API Ready (${snap.userWhatsApp})"
        } else {
            "WhatsApp not connected - You will only get App Notifications"
        }
    }

    fun enqueueMessage(body: String, recipientOverride: String? = null, nowMs: Long = System.currentTimeMillis()) {
        val item = WhatsAppMessageItem(
            id = UUID.randomUUID().toString(),
            recipient = recipientOverride ?: OWNER_WHATSAPP,
            body = body,
            status = "QUEUED",
            createdAtMs = nowMs
        )
        synchronized(queue) {
            queue.addLast(item)
            _history.value = (listOf(item) + _history.value).take(50)
        }
    }

    fun formatSignalMessage(
        pair: String,
        direction: String,
        confidence: Int,
        score: Int,
        entry: String,
        sl: String,
        tp1: String,
        tp2: String,
        netRr: Double,
        lot: Double,
        reason: String,
        session: String,
        newsStatus: String,
        source: String
    ): String {
        return """
            APEX-7 PRO SIGNAL - $pair $direction 🚀
            Confidence: $confidence% | Score: $score/13
            Entry: $entry | SL: $sl | TP1: $tp1 | TP2: $tp2
            Net R:R: 1:${"%.1f".format(netRr)} | Lot: ${"%.2f".format(lot)} | Risk: 1%
            Reason: $reason
            Session: $session | News: $newsStatus | Source: $source
            App: Open APEX-7 PRO to view
        """.trimIndent()
    }

    fun formatRejectedMessage(
        pair: String,
        reason: String,
        score: Int,
        confidence: Int
    ): String {
        return """
            APEX-7 PRO - TRADE REJECTED - $pair ❌
            Reason: $reason
            Score: $score/13 | Confidence: $confidence%
            App: Check Signals screen
        """.trimIndent()
    }

    fun isAuthorizedCommandSender(senderNumber: String): Boolean {
        val normalized = senderNumber.replace("[^+0-9]".toRegex(), "")
        return normalized == OWNER_WHATSAPP || normalized == "233545877775"
    }

    suspend fun logUnauthorizedCommand(senderNumber: String, command: String, nowMs: Long = System.currentTimeMillis()) {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        auditDao.insert(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                eventType = "WA_UNAUTHORIZED_CMD",
                actor = senderNumber,
                details = "Ignored command '$command' from unauthorized number",
                timestampUtc = fmt.format(Date(nowMs)),
                createdAtMs = nowMs
            )
        )
    }

    private suspend fun processNextIfDue() {
        val now = System.currentTimeMillis()
        if (lastSentMs > 0L && now - lastSentMs < RATE_LIMIT_INTERVAL_MS) return

        val next = synchronized(queue) {
            if (queue.isEmpty()) null else queue.removeFirst()
        } ?: return

        val snap = prefs.getSnapshot()
        val recipient = next.recipient.ifBlank { snap.userWhatsApp }.replace("[^0-9]".toRegex(), "")
        val statusResult = if (snap.waToken.isNotBlank() && snap.waPhoneId.isNotBlank()) {
            sendViaCloudApi(snap.waToken, snap.waPhoneId, recipient, next.body)
        } else {
            _connectionStatus.value = "WhatsApp not connected - You will only get App Notifications"
            "LOCAL_QUEUED_NO_CREDENTIALS"
        }
        lastSentMs = System.currentTimeMillis()
        val updated = next.copy(status = statusResult, sentAtMs = lastSentMs)
        _history.value = _history.value.map { if (it.id == updated.id) updated else it }
    }

    private fun sendViaCloudApi(token: String, phoneId: String, toDigits: String, text: String): String {
        return try {
            val escaped = text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
            val json = """{"messaging_product":"whatsapp","to":"$toDigits","type":"text","text":{"body":"$escaped"}}"""
            val req = Request.Builder()
                .url("https://graph.facebook.com/v21.0/$phoneId/messages")
                .addHeader("Authorization", "Bearer $token")
                .post(json.toRequestBody("application/json".toMediaType()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) "SENT_CLOUD_API" else "CLOUD_ERR_${resp.code}"
            }
        } catch (_: Exception) {
            "CLOUD_SEND_FAILED"
        }
    }
}
