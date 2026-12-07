package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "licenses")
data class LicenseEntity(
    @PrimaryKey val keyHash: String,
    val maskedKey: String,
    val type: String,
    val durationDays: Int?, // null for LIFETIME
    val maxDevices: Int,
    val allowLive: Boolean,
    val maxAccounts: Int,
    val status: String, // UNUSED, ACTIVE, EXPIRED, REVOKED
    val boundDevicesJson: String, // comma-separated device IDs
    val boundDeviceNamesJson: String,
    val expiresAtEpochMs: Long?,
    val failedAttempts: Int = 0,
    val lastDeactivationEpochMs: Long = 0L,
    val isMaster: Boolean = false
)

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val label: String,
    val brokerServer: String,
    val loginId: String,
    val encryptedPassword: String,
    val balance: Double,
    val equity: Double,
    val leverage: Int,
    val pingMs: Int,
    val isConnected: Boolean,
    val isPaper: Boolean,
    val lotMultiplier: Double,
    val isMasterAccount: Boolean,
    val dailyLossPct: Double,
    val weeklyLossPct: Double,
    val tradesToday: Int,
    val consecutiveLosses: Int,
    val consecutiveWins: Int,
    val lastLossTimeMs: Long,
    val cooldownUntilMs: Long,
    val dayLocked: Boolean,
    val weekLocked: Boolean
)

@Entity(tableName = "trades")
data class TradeEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val pair: String,
    val direction: String,
    val entryPrice: Double,
    val currentPrice: Double,
    val sl: Double,
    val tp1: Double,
    val tp2: Double,
    val tp3: Double?,
    val lot: Double,
    val remainingLot: Double,
    val riskPercent: Double,
    val spreadPoints: Int,
    val commission: Double,
    val slippage: Double,
    val swap: Double,
    val pnlNet: Double,
    val state: String, // PENDING, PARTIAL, FILLED, MANAGED, CLOSED
    val agentLog: String,
    val idempotencyKey: String,
    val isPaper: Boolean,
    val openedAtGmt: String,
    val closedAtGmt: String?,
    val openedAtMs: Long
)

@Entity(tableName = "signals")
data class SignalEntity(
    @PrimaryKey val id: String,
    val pair: String,
    val direction: String,
    val confidence: Int,
    val score: Int,
    val entry: Double,
    val sl: Double,
    val tp1: Double,
    val tp2: Double,
    val netRr: Double,
    val lot: Double,
    val reason: String,
    val session: String,
    val newsStatus: String,
    val source: String, // Live / Photo Scan
    val status: String, // APPROVED / REJECTED / BLOCKED
    val rejectionReason: String?,
    val isPhotoSignal: Boolean,
    val timestampGmt: String,
    val createdAtMs: Long
)

@Entity(tableName = "journal")
data class JournalEntity(
    @PrimaryKey val id: String,
    val tradeId: String?,
    val pair: String,
    val direction: String,
    val entry: Double,
    val exitPrice: Double?,
    val sl: Double,
    val tp1: Double,
    val tp2: Double,
    val lot: Double,
    val confidence: Int,
    val score: Int,
    val reasons: String,
    val session: String,
    val news: String,
    val slippage: Double,
    val commission: Double,
    val swap: Double,
    val result: String, // WIN, LOSS, BREAKEVEN, PHOTO_SCAN, OPEN
    val pnlNet: Double,
    val userNotes: String,
    val photoPath: String?,
    val enhancedPhotoPath: String?,
    val visionAnalysisJson: String?,
    val timestampGmt: String,
    val createdAtMs: Long
)

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey val id: String,
    val type: String,
    val pair: String,
    val timeGmt: String,
    val message: String,
    val tradeId: String?,
    val isRead: Boolean,
    val createdAtMs: Long
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val eventType: String,
    val actor: String,
    val details: String,
    val timestampUtc: String,
    val createdAtMs: Long
)

@Entity(tableName = "consents")
data class ConsentRecordEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val exactPhrase: String,
    val utcTimestamp: String,
    val ipAddress: String,
    val appVersion: String
)

@Entity(tableName = "config_versions")
data class ConfigVersionEntity(
    @PrimaryKey val version: Int,
    val pairsCsv: String,
    val whatsAppNumber: String,
    val killzoneEnabled: Boolean,
    val fridayCloseEnabled: Boolean,
    val cameraQuality: String,
    val notifySignals: Boolean,
    val notifyRejected: Boolean,
    val notifyClosed: Boolean,
    val notifyRisk: Boolean,
    val sensitivityDeltaPct: Int,
    val systemLockStartMs: Long,
    val systemChangeUnlocked: Boolean,
    val createdAtMs: Long
)

@Entity(tableName = "agent_states")
data class AgentStateEntity(
    @PrimaryKey val agentNumber: Int, // 0 = Master, 1..9 = Agents
    val name: String,
    val roleDescription: String,
    val isEnabled: Boolean,
    val isLockedOn: Boolean,
    val statusLabel: String,
    val lastAction: String,
    val blockedCount: Int,
    val approvedCount: Int
)
