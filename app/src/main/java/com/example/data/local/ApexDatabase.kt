package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.LicenseStatus
import com.example.data.model.LicenseType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Database(
    entities = [
        LicenseEntity::class,
        AccountEntity::class,
        TradeEntity::class,
        SignalEntity::class,
        JournalEntity::class,
        NotificationEntity::class,
        AuditLogEntity::class,
        ConsentRecordEntity::class,
        ConfigVersionEntity::class,
        AgentStateEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ApexDatabase : RoomDatabase() {
    abstract fun licenseDao(): LicenseDao
    abstract fun accountDao(): AccountDao
    abstract fun tradeDao(): TradeDao
    abstract fun signalDao(): SignalDao
    abstract fun journalDao(): JournalDao
    abstract fun notificationDao(): NotificationDao
    abstract fun auditDao(): AuditDao
    abstract fun configDao(): ConfigDao
    abstract fun agentDao(): AgentDao

    companion object {
        @Volatile
        private var INSTANCE: ApexDatabase? = null

        fun getInstance(context: Context): ApexDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ApexDatabase::class.java,
                    "apex7_pro.db"
                ).build().also { INSTANCE = it }
            }
        }

        /**
         * Seeds ONLY SHA-256 hashes of the 5 pre-loaded license keys, 9 Agents + Master,
         * initial v1 config, and primary Paper account on first startup.
         * Plaintext activation keys are NEVER stored in code or DB.
         */
        suspend fun seedOnFirstStartup(db: ApexDatabase) = withContext(Dispatchers.IO) {
            if (db.licenseDao().count() == 0) {
                val seededLicenses = listOf(
                    LicenseEntity(
                        keyHash = "e64bf443430e5c7ec2d9059ca240870abe536429204d0494e68255c1569f1914",
                        maskedKey = "****-****-AVLQ",
                        type = LicenseType.TRIAL_7D.label,
                        durationDays = 7,
                        maxDevices = 1,
                        allowLive = false,
                        maxAccounts = 1,
                        status = LicenseStatus.UNUSED.name,
                        boundDevicesJson = "",
                        boundDeviceNamesJson = "",
                        expiresAtEpochMs = null,
                        isMaster = false
                    ),
                    LicenseEntity(
                        keyHash = "4bfc08f8f1c495c711957dd85f06fb7bf40e204d36486bfca9f0bf9af19cf4e2",
                        maskedKey = "****-****-14NR",
                        type = LicenseType.MONTHLY.label,
                        durationDays = 30,
                        maxDevices = 1,
                        allowLive = true,
                        maxAccounts = 2,
                        status = LicenseStatus.UNUSED.name,
                        boundDevicesJson = "",
                        boundDeviceNamesJson = "",
                        expiresAtEpochMs = null,
                        isMaster = false
                    ),
                    LicenseEntity(
                        keyHash = "9a70b9b75f5f44389fb20693c7d13d1d59f2f771dcd96ca7979a48662eecea00",
                        maskedKey = "****-****-1DPO",
                        type = LicenseType.MONTHLY.label,
                        durationDays = 30,
                        maxDevices = 1,
                        allowLive = true,
                        maxAccounts = 2,
                        status = LicenseStatus.UNUSED.name,
                        boundDevicesJson = "",
                        boundDeviceNamesJson = "",
                        expiresAtEpochMs = null,
                        isMaster = false
                    ),
                    LicenseEntity(
                        keyHash = "35dc3b23d6fab6eedbf74579ebc026503848f37059113b135971e7b3d92d3802",
                        maskedKey = "****-****-N2FG",
                        type = LicenseType.YEARLY.label,
                        durationDays = 365,
                        maxDevices = 2,
                        allowLive = true,
                        maxAccounts = 3,
                        status = LicenseStatus.UNUSED.name,
                        boundDevicesJson = "",
                        boundDeviceNamesJson = "",
                        expiresAtEpochMs = null,
                        isMaster = false
                    ),
                    LicenseEntity(
                        keyHash = "e8a059672a4500c33f77c3fac6b6826016820196904968884968f733976fe273",
                        maskedKey = "****-****-9UQE",
                        type = LicenseType.LIFETIME.label,
                        durationDays = null,
                        maxDevices = 3,
                        allowLive = true,
                        maxAccounts = 5,
                        status = LicenseStatus.UNUSED.name,
                        boundDevicesJson = "",
                        boundDeviceNamesJson = "",
                        expiresAtEpochMs = null,
                        isMaster = true
                    )
                )
                db.licenseDao().insertIgnore(seededLicenses)
            }

            if (db.agentDao().getAll().isEmpty()) {
                val agents = listOf(
                    AgentStateEntity(0, "Master Agent", "Boss trader. Final approval & veto.", true, false, "ACTIVE", "Ready to validate Master Flow", 0, 0),
                    AgentStateEntity(1, "Market Reader", "13-strategy confluence scanner.", true, false, "ACTIVE", "Monitoring 6 pairs on M15", 0, 0),
                    AgentStateEntity(2, "Risk Manager", "1% risk, 1:2 Net R:R, correlation, drawdown.", true, true, "LOCKED ON", "Risk limits enforced (cannot disable)", 0, 0),
                    AgentStateEntity(3, "Execution Agent", "Order dispatch, SL/TP, TP1 50% partial, BE.", true, false, "ACTIVE", "Paper execution ready", 0, 0),
                    AgentStateEntity(4, "Timing Agent", "GMT Killzones, news blackout, market hours.", true, false, "ACTIVE", "Checking GMT session & news", 0, 0),
                    AgentStateEntity(5, "Psychology Agent", "Cooldowns, revenge & FOMO prevention.", true, false, "ACTIVE", "0/3 daily trades used", 0, 0),
                    AgentStateEntity(6, "Review Agent", "SQLite journal, daily/weekly reports, backtests.", true, false, "ACTIVE", "Journal & Monte Carlo ready", 0, 0),
                    AgentStateEntity(7, "System Agent", "90-day system lock, config versioning, health.", true, false, "ACTIVE", "All agents validated", 0, 0),
                    AgentStateEntity(8, "Optimization Agent", "Sunday 23:00 GMT +/-5% tuning advisor.", true, false, "ACTIVE", "Awaiting weekly 100-trade window", 0, 0),
                    AgentStateEntity(9, "Vision Agent", "Chart photo enhancement & price structure scan.", true, false, "ACTIVE", "Enhancement + Vision pipeline ready", 0, 0)
                )
                db.agentDao().insertIgnore(agents)
            }

            if (db.configDao().getLatest() == null) {
                db.configDao().insert(
                    ConfigVersionEntity(
                        version = 1,
                        pairsCsv = "EUR/USD,GBP/USD,USD/JPY,USD/CHF,AUD/USD,XAU/USD",
                        whatsAppNumber = "+233 54 587 7775",
                        killzoneEnabled = true,
                        fridayCloseEnabled = true,
                        cameraQuality = "HIGH",
                        notifySignals = true,
                        notifyRejected = true,
                        notifyClosed = true,
                        notifyRisk = true,
                        sensitivityDeltaPct = 0,
                        systemLockStartMs = System.currentTimeMillis(),
                        systemChangeUnlocked = false,
                        createdAtMs = System.currentTimeMillis()
                    )
                )
            }

            if (db.accountDao().getAll().isEmpty()) {
                db.accountDao().upsert(
                    AccountEntity(
                        id = "acct_master_paper",
                        label = "Exness Paper Primary",
                        brokerServer = "Exness-MT5Trial",
                        loginId = "",
                        encryptedPassword = "",
                        balance = 10_000.0,
                        equity = 10_000.0,
                        leverage = 500,
                        pingMs = 0,
                        isConnected = false,
                        isPaper = true,
                        lotMultiplier = 1.0,
                        isMasterAccount = true,
                        dailyLossPct = 0.0,
                        weeklyLossPct = 0.0,
                        tradesToday = 0,
                        consecutiveLosses = 0,
                        consecutiveWins = 0,
                        lastLossTimeMs = 0L,
                        cooldownUntilMs = 0L,
                        dayLocked = false,
                        weekLocked = false
                    )
                )
            }
        }
    }
}
