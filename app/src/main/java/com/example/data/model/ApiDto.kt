package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ApiResponse<T>(
    val ok: Boolean,
    val data: T? = null,
    val error: String? = null,
    @Json(name = "request_id") val requestId: String? = null
)

@JsonClass(generateAdapter = true)
data class LicenseActivateRequest(
    val key: String,
    @Json(name = "device_id") val deviceId: String,
    @Json(name = "device_name") val deviceName: String
)

@JsonClass(generateAdapter = true)
data class LicenseDeactivateRequest(
    @Json(name = "device_id") val deviceId: String
)

@JsonClass(generateAdapter = true)
data class LicenseActivateData(
    @Json(name = "masked_key") val maskedKey: String,
    val type: String,
    @Json(name = "expires_at") val expiresAt: String?,
    @Json(name = "days_left") val daysLeft: Int?,
    @Json(name = "allow_live") val allowLive: Boolean,
    @Json(name = "max_devices") val maxDevices: Int,
    @Json(name = "devices_used") val devicesUsed: Int,
    @Json(name = "max_accounts") val maxAccounts: Int,
    @Json(name = "is_master") val isMaster: Boolean
)

@JsonClass(generateAdapter = true)
data class AuthLoginRequest(
    val email: String,
    val password: String
)

@JsonClass(generateAdapter = true)
data class AuthTwoFactorRequest(
    val code: String
)

@JsonClass(generateAdapter = true)
data class AuthRefreshRequest(
    @Json(name = "refresh_token") val refreshToken: String
)

@JsonClass(generateAdapter = true)
data class AuthTokensData(
    @Json(name = "access_token") val accessToken: String,
    @Json(name = "refresh_token") val refreshToken: String,
    @Json(name = "requires_2fa") val requires2fa: Boolean = false
)

@JsonClass(generateAdapter = true)
data class Mt5ConnectRequest(
    val server: String,
    val login: String,
    @Json(name = "encrypted_password") val encryptedPassword: String,
    @Json(name = "whatsapp_number") val whatsappNumber: String,
    @Json(name = "is_paper") val isPaper: Boolean,
    @Json(name = "risk_consent_phrase") val riskConsentPhrase: String? = null
)

@JsonClass(generateAdapter = true)
data class AccountSummaryDto(
    val balance: Double,
    val equity: Double,
    val leverage: Int,
    val ping: Int,
    val spread: Double,
    @Json(name = "is_paper") val isPaper: Boolean,
    @Json(name = "connected") val connected: Boolean
)

@JsonClass(generateAdapter = true)
data class TradeDto(
    val id: String,
    val pair: String,
    val direction: String,
    val entry: Double,
    val current: Double,
    val sl: Double,
    val tp1: Double,
    val tp2: Double,
    val lot: Double,
    @Json(name = "pnl_net") val pnlNet: Double,
    val status: String
)

@JsonClass(generateAdapter = true)
data class SignalDto(
    val id: String,
    val pair: String,
    val direction: String,
    val confidence: Int,
    val score: Int,
    val entry: Double,
    val sl: Double,
    val tp1: Double,
    val tp2: Double,
    @Json(name = "net_rr") val netRr: Double,
    val reason: String,
    val status: String,
    @Json(name = "rejection_reason") val rejectionReason: String? = null,
    @Json(name = "is_photo") val isPhoto: Boolean = false
)

@JsonClass(generateAdapter = true)
data class RulesUpdateRequest(
    val pairs: List<String>,
    @Json(name = "whatsapp_number") val whatsappNumber: String,
    @Json(name = "killzone_enabled") val killzoneEnabled: Boolean,
    @Json(name = "camera_quality") val cameraQuality: String,
    @Json(name = "notify_signals") val notifySignals: Boolean,
    @Json(name = "notify_rejected") val notifyRejected: Boolean,
    @Json(name = "notify_closed") val notifyClosed: Boolean,
    @Json(name = "notify_risk") val notifyRisk: Boolean
)

@JsonClass(generateAdapter = true)
data class AgentToggleRequest(
    @Json(name = "agent_number") val agentNumber: Int,
    val enabled: Boolean
)

@JsonClass(generateAdapter = true)
data class AgentDto(
    @Json(name = "agent_number") val agentNumber: Int,
    val name: String,
    val enabled: Boolean,
    @Json(name = "last_action") val lastAction: String,
    @Json(name = "blocked_count") val blockedCount: Int,
    @Json(name = "approved_count") val approvedCount: Int
)

@JsonClass(generateAdapter = true)
data class BacktestRequestDto(
    val pair: String,
    @Json(name = "start_year") val startYear: Int,
    @Json(name = "end_year") val endYear: Int
)

@JsonClass(generateAdapter = true)
data class KillSwitchData(
    @Json(name = "closed_trades") val closedTrades: Int,
    @Json(name = "cancelled_pending") val cancelledPending: Int,
    @Json(name = "timestamp_utc") val timestampUtc: String
)

@JsonClass(generateAdapter = true)
data class AdminGenerateKeyRequest(
    val type: String,
    @Json(name = "duration_days") val durationDays: Int?,
    @Json(name = "max_devices") val maxDevices: Int,
    @Json(name = "allow_live") val allowLive: Boolean,
    @Json(name = "max_accounts") val maxAccounts: Int
)

@JsonClass(generateAdapter = true)
data class AdminRevokeKeyRequest(
    @Json(name = "key_hash") val keyHash: String
)

@JsonClass(generateAdapter = true)
data class AdminKeyDto(
    @Json(name = "key_hash") val keyHash: String,
    @Json(name = "masked_key") val maskedKey: String,
    val type: String,
    val status: String,
    @Json(name = "devices_used") val devicesUsed: Int,
    @Json(name = "max_devices") val maxDevices: Int
)
