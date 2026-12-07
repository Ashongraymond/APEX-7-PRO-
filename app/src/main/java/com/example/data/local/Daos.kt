package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LicenseDao {
    @Query("SELECT * FROM licenses")
    fun observeAll(): Flow<List<LicenseEntity>>

    @Query("SELECT * FROM licenses")
    suspend fun getAll(): List<LicenseEntity>

    @Query("SELECT * FROM licenses WHERE keyHash = :hash LIMIT 1")
    suspend fun getByHash(hash: String): LicenseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(license: LicenseEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(licenses: List<LicenseEntity>)

    @Query("SELECT COUNT(*) FROM licenses")
    suspend fun count(): Int
}

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY isMasterAccount DESC, id ASC")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts")
    suspend fun getAll(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: AccountEntity)

    @Update
    suspend fun update(account: AccountEntity)
}

@Dao
interface TradeDao {
    @Query("SELECT * FROM trades ORDER BY openedAtMs DESC")
    fun observeAllTrades(): Flow<List<TradeEntity>>

    @Query("SELECT * FROM trades WHERE state != 'CLOSED'")
    suspend fun getOpenTrades(): List<TradeEntity>

    @Query("SELECT * FROM trades WHERE state != 'CLOSED' AND accountId = :accountId")
    suspend fun getOpenTradesForAccount(accountId: String): List<TradeEntity>

    @Query("SELECT * FROM trades WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TradeEntity?

    @Query("SELECT COUNT(*) FROM trades WHERE idempotencyKey = :key")
    suspend fun countByIdempotencyKey(key: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(trade: TradeEntity)
}

@Dao
interface SignalDao {
    @Query("SELECT * FROM signals ORDER BY createdAtMs DESC")
    fun observeAllSignals(): Flow<List<SignalEntity>>

    @Query("SELECT * FROM signals WHERE pair = :pair ORDER BY createdAtMs DESC LIMIT 1")
    suspend fun getLatestForPair(pair: String): SignalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(signal: SignalEntity)
}

@Dao
interface JournalDao {
    @Query("SELECT * FROM journal ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<JournalEntity>>

    @Query("SELECT * FROM journal ORDER BY createdAtMs DESC")
    suspend fun getAll(): List<JournalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: JournalEntity)

    @Query("UPDATE journal SET userNotes = :notes WHERE id = :id")
    suspend fun updateNotes(id: String, notes: String)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: NotificationEntity)

    @Query("UPDATE notifications SET isRead = 1")
    suspend fun markAllRead()

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markRead(id: String)
}

@Dao
interface AuditDao {
    @Query("SELECT * FROM audit_logs ORDER BY createdAtMs DESC LIMIT 200")
    fun observeAll(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: AuditLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConsent(consent: ConsentRecordEntity)

    @Query("SELECT * FROM consents ORDER BY utcTimestamp DESC")
    fun observeConsents(): Flow<List<ConsentRecordEntity>>
}

@Dao
interface ConfigDao {
    @Query("SELECT * FROM config_versions ORDER BY version DESC LIMIT 1")
    fun observeLatest(): Flow<ConfigVersionEntity?>

    @Query("SELECT * FROM config_versions ORDER BY version DESC")
    fun observeAllVersions(): Flow<List<ConfigVersionEntity>>

    @Query("SELECT * FROM config_versions ORDER BY version DESC LIMIT 1")
    suspend fun getLatest(): ConfigVersionEntity?

    @Query("SELECT * FROM config_versions WHERE version = :version LIMIT 1")
    suspend fun getByVersion(version: Int): ConfigVersionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(config: ConfigVersionEntity)
}

@Dao
interface AgentDao {
    @Query("SELECT * FROM agent_states ORDER BY agentNumber ASC")
    fun observeAll(): Flow<List<AgentStateEntity>>

    @Query("SELECT * FROM agent_states ORDER BY agentNumber ASC")
    suspend fun getAll(): List<AgentStateEntity>

    @Query("SELECT * FROM agent_states WHERE agentNumber = :number LIMIT 1")
    suspend fun getByNumber(number: Int): AgentStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(agent: AgentStateEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(agents: List<AgentStateEntity>)
}
