package com.example.domain.engine

import com.example.data.local.AuditDao
import com.example.data.local.AuditLogEntity
import com.example.data.local.LicenseDao
import com.example.data.local.LicenseEntity
import com.example.data.local.PreferencesStore
import com.example.data.model.LicenseStatus
import com.example.data.model.LicenseType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.ceil

sealed class LicenseResult {
    data class Success(val license: LicenseEntity) : LicenseResult()
    data class Error(val message: String) : LicenseResult()
}

class LicenseEngine(
    private val licenseDao: LicenseDao,
    private val auditDao: AuditDao,
    private val prefs: PreferencesStore,
    private val onWhatsAppAlert: suspend (String) -> Unit,
    private val onAppAlert: suspend (String, String) -> Unit
) {
    private val attemptTimestamps = ArrayDeque<Long>()

    companion object {
        const val OFFLINE_GRACE_MS = 48L * 60L * 60L * 1000L
        const val RECHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L
        const val DEACTIVATE_COOLDOWN_MS = 7L * 24L * 60L * 60L * 1000L
        const val RATE_LIMIT_MAX_ATTEMPTS = 5
        const val RATE_LIMIT_WINDOW_MS = 60_000L
    }

    suspend fun activateKey(
        rawKey: String,
        deviceId: String,
        deviceName: String,
        nowMs: Long = System.currentTimeMillis()
    ): LicenseResult {
        // Rate limit: 5 attempts per minute
        while (attemptTimestamps.isNotEmpty() && nowMs - attemptTimestamps.first() > RATE_LIMIT_WINDOW_MS) {
            attemptTimestamps.removeFirst()
        }
        if (attemptTimestamps.size >= RATE_LIMIT_MAX_ATTEMPTS) {
            return LicenseResult.Error("Rate limit exceeded. Try again in 60 seconds.")
        }
        attemptTimestamps.addLast(nowMs)

        val normalized = rawKey.trim().uppercase()
        val hash = CryptoUtil.sha256(normalized)
        val existing = licenseDao.getByHash(hash) ?: return LicenseResult.Error("Invalid Key")

        if (existing.status == LicenseStatus.REVOKED.name) {
            return LicenseResult.Error("Key Revoked")
        }

        val currentExpiry = existing.expiresAtEpochMs
        if (existing.status == LicenseStatus.EXPIRED.name || (currentExpiry != null && nowMs > currentExpiry)) {
            val updated = existing.copy(status = LicenseStatus.EXPIRED.name)
            licenseDao.upsert(updated)
            return LicenseResult.Error("Key Expired")
        }

        val boundDevices = existing.boundDevicesJson
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toMutableList()
        val boundNames = existing.boundDeviceNamesJson
            .split("|")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toMutableList()

        val alreadyBound = deviceId in boundDevices
        if (!alreadyBound && boundDevices.size >= existing.maxDevices) {
            val newFailures = existing.failedAttempts + 1
            val shouldRevoke = newFailures >= 3
            val updated = existing.copy(
                failedAttempts = newFailures,
                status = if (shouldRevoke) LicenseStatus.REVOKED.name else existing.status
            )
            licenseDao.upsert(updated)

            val alertMsg = if (shouldRevoke) {
                "APEX-7 SECURITY ALERT: Key ${existing.maskedKey} AUTO-REVOKED after 3 excess device attempts from $deviceName."
            } else {
                "APEX-7 SECURITY ALERT: Excess device attempt #${newFailures}/3 on key ${existing.maskedKey} from $deviceName."
            }
            onWhatsAppAlert(alertMsg)
            onAppAlert("LICENSE WARNING", alertMsg)
            logAudit("LICENSE_ANTI_SHARE", deviceId, alertMsg, nowMs)
            return LicenseResult.Error(if (shouldRevoke) "Key Revoked" else "Key Already Used On Max Devices")
        }

        if (!alreadyBound) {
            boundDevices.add(deviceId)
            boundNames.add(deviceName)
        }

        val newExpiresAt = existing.expiresAtEpochMs ?: existing.durationDays?.let { days ->
            nowMs + days.toLong() * 24L * 60L * 60L * 1000L
        }

        val activated = existing.copy(
            status = LicenseStatus.ACTIVE.name,
            boundDevicesJson = boundDevices.joinToString(","),
            boundDeviceNamesJson = boundNames.joinToString("|"),
            expiresAtEpochMs = newExpiresAt
        )
        licenseDao.upsert(activated)
        prefs.setActiveLicense(activated.keyHash, nowMs)
        logAudit("LICENSE_ACTIVATED", deviceId, "Activated ${activated.type} (${activated.maskedKey})", nowMs)
        return LicenseResult.Success(activated)
    }

    suspend fun verifyActiveLicense(deviceId: String, nowMs: Long = System.currentTimeMillis()): LicenseEntity? {
        val snapshot = prefs.getSnapshot()
        val hash = snapshot.activeLicenseHash ?: return null
        val license = licenseDao.getByHash(hash) ?: return null

        if (license.status == LicenseStatus.REVOKED.name) {
            prefs.setActiveLicense(null, nowMs)
            return null
        }

        val bound = license.boundDevicesJson.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (deviceId !in bound) {
            prefs.setActiveLicense(null, nowMs)
            return null
        }

        val expires = license.expiresAtEpochMs
        if (expires != null && nowMs > expires) {
            licenseDao.upsert(license.copy(status = LicenseStatus.EXPIRED.name))
            prefs.setActiveLicense(null, nowMs)
            onAppAlert("LICENSE WARNING", "License ${license.maskedKey} expired. Robot halted; open trades keep SL/TP.")
            onWhatsAppAlert("APEX-7 PRO: License ${license.maskedKey} EXPIRED. App locked until renewed.")
            return null
        }

        if (snapshot.lastLicenseCheckMs > 0L && (nowMs - snapshot.lastLicenseCheckMs) > OFFLINE_GRACE_MS) {
            prefs.setActiveLicense(null, nowMs)
            onAppAlert("LICENSE WARNING", "48h offline grace exceeded. Re-verify activation.")
            return null
        }

        if (nowMs - snapshot.lastLicenseCheckMs >= RECHECK_INTERVAL_MS) {
            prefs.setActiveLicense(hash, nowMs)
            if (expires != null) {
                val daysLeft = daysRemaining(license, nowMs)
                if (daysLeft != null && daysLeft <= 3) {
                    onAppAlert("LICENSE WARNING", "License expires in $daysLeft days.")
                    onWhatsAppAlert("APEX-7 PRO WARNING: License ${license.maskedKey} has $daysLeft days left.")
                }
            }
        }
        return license
    }

    suspend fun deactivateDevice(
        deviceId: String,
        nowMs: Long = System.currentTimeMillis()
    ): LicenseResult {
        val hash = prefs.getSnapshot().activeLicenseHash ?: return LicenseResult.Error("No active license")
        val license = licenseDao.getByHash(hash) ?: return LicenseResult.Error("Invalid Key")

        if (license.lastDeactivationEpochMs > 0L && (nowMs - license.lastDeactivationEpochMs) < DEACTIVATE_COOLDOWN_MS) {
            val remainingDays = ceil((DEACTIVATE_COOLDOWN_MS - (nowMs - license.lastDeactivationEpochMs)) / (24.0 * 3600_000.0)).toInt()
            return LicenseResult.Error("Deactivation limit: 1 per 7 days ($remainingDays day(s) left)")
        }

        val devices = license.boundDevicesJson.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
        val names = license.boundDeviceNamesJson.split("|").map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
        val idx = devices.indexOf(deviceId)
        if (idx >= 0) {
            devices.removeAt(idx)
            if (idx < names.size) names.removeAt(idx)
        }

        val updated = license.copy(
            boundDevicesJson = devices.joinToString(","),
            boundDeviceNamesJson = names.joinToString("|"),
            lastDeactivationEpochMs = nowMs
        )
        licenseDao.upsert(updated)
        prefs.setActiveLicense(null, nowMs)
        logAudit("DEVICE_DEACTIVATED", deviceId, "Freed 1 slot on ${updated.maskedKey}", nowMs)
        return LicenseResult.Success(updated)
    }

    suspend fun generateKeyAsMaster(
        type: LicenseType,
        maxDevices: Int,
        allowLive: Boolean,
        maxAccounts: Int,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<String, LicenseEntity> {
        val plainKey = CryptoUtil.generateActivationKey()
        val hash = CryptoUtil.sha256(plainKey)
        val duration = when (type) {
            LicenseType.TRIAL_7D -> 7
            LicenseType.MONTHLY -> 30
            LicenseType.YEARLY -> 365
            LicenseType.LIFETIME -> null
        }
        val entity = LicenseEntity(
            keyHash = hash,
            maskedKey = CryptoUtil.maskKey(plainKey),
            type = type.label,
            durationDays = duration,
            maxDevices = maxDevices.coerceIn(1, 5),
            allowLive = allowLive,
            maxAccounts = maxAccounts.coerceIn(1, 10),
            status = LicenseStatus.UNUSED.name,
            boundDevicesJson = "",
            boundDeviceNamesJson = "",
            expiresAtEpochMs = null,
            isMaster = false
        )
        licenseDao.upsert(entity)
        logAudit("ADMIN_KEY_GENERATED", "MASTER", "Generated ${entity.type} ${entity.maskedKey}", nowMs)
        return plainKey to entity
    }

    suspend fun revokeKeyAsMaster(keyHash: String, nowMs: Long = System.currentTimeMillis()) {
        val existing = licenseDao.getByHash(keyHash) ?: return
        if (existing.isMaster) return
        licenseDao.upsert(existing.copy(status = LicenseStatus.REVOKED.name))
        logAudit("ADMIN_KEY_REVOKED", "MASTER", "Revoked ${existing.maskedKey}", nowMs)
    }

    fun daysRemaining(license: LicenseEntity, nowMs: Long = System.currentTimeMillis()): Int? {
        val expires = license.expiresAtEpochMs ?: return null
        val diff = expires - nowMs
        if (diff <= 0L) return 0
        return ceil(diff / (24.0 * 60.0 * 60.0 * 1000.0)).toInt()
    }

    fun formatHeaderBadge(license: LicenseEntity?, nowMs: Long = System.currentTimeMillis()): String {
        if (license == null) return "License: LOCKED"
        val days = daysRemaining(license, nowMs)
        return if (days == null) "License: LIFETIME" else "License: $days days left"
    }

    private suspend fun logAudit(event: String, actor: String, details: String, nowMs: Long) {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        auditDao.insert(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                eventType = event,
                actor = actor,
                details = details,
                timestampUtc = fmt.format(Date(nowMs)),
                createdAtMs = nowMs
            )
        )
    }
}
