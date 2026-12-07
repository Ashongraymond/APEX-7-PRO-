package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "apex7_prefs")

class PreferencesStore(private val context: Context) {
    companion object {
        private val KEY_ACTIVE_LICENSE_HASH = stringPreferencesKey("active_license_hash")
        private val KEY_LAST_LICENSE_CHECK_MS = longPreferencesKey("last_license_check_ms")
        private val KEY_DEVICE_ID = stringPreferencesKey("device_id")
        private val KEY_BACKEND_URL = stringPreferencesKey("backend_url")
        private val KEY_JWT_TOKEN = stringPreferencesKey("jwt_token")
        private val KEY_REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        private val KEY_USER_WHATSAPP = stringPreferencesKey("user_whatsapp")
        private val KEY_OPENAI_KEY = stringPreferencesKey("openai_key")
        private val KEY_FINNHUB_KEY = stringPreferencesKey("finnhub_key")
        private val KEY_WA_TOKEN = stringPreferencesKey("wa_token")
        private val KEY_WA_PHONE_ID = stringPreferencesKey("wa_phone_id")
        private val KEY_ROBOT_PAUSED = booleanPreferencesKey("robot_paused")
        private val KEY_BROKER_CONNECTED = booleanPreferencesKey("broker_connected")
        private val KEY_TRADING_MODE = stringPreferencesKey("trading_mode")
    }

    val activeLicenseHashFlow: Flow<String?> = context.dataStore.data.map { it[KEY_ACTIVE_LICENSE_HASH] }
    val lastLicenseCheckMsFlow: Flow<Long> = context.dataStore.data.map { it[KEY_LAST_LICENSE_CHECK_MS] ?: 0L }
    val backendUrlFlow: Flow<String> = context.dataStore.data.map { it[KEY_BACKEND_URL] ?: "" }
    val jwtTokenFlow: Flow<String> = context.dataStore.data.map { it[KEY_JWT_TOKEN] ?: "" }
    val userWhatsAppFlow: Flow<String> = context.dataStore.data.map { it[KEY_USER_WHATSAPP] ?: "+233 54 587 7775" }
    val robotPausedFlow: Flow<Boolean> = context.dataStore.data.map { it[KEY_ROBOT_PAUSED] ?: false }
    val tradingModeFlow: Flow<String> = context.dataStore.data.map { it[KEY_TRADING_MODE] ?: "PAPER" }
    val openAiKeyFlow: Flow<String> = context.dataStore.data.map { it[KEY_OPENAI_KEY] ?: "" }
    val finnhubKeyFlow: Flow<String> = context.dataStore.data.map { it[KEY_FINNHUB_KEY] ?: "" }
    val waTokenFlow: Flow<String> = context.dataStore.data.map { it[KEY_WA_TOKEN] ?: "" }
    val waPhoneIdFlow: Flow<String> = context.dataStore.data.map { it[KEY_WA_PHONE_ID] ?: "" }

    suspend fun getOrCreateDeviceId(fallbackGenerator: () -> String): String {
        val current = context.dataStore.data.map { it[KEY_DEVICE_ID] }.first()
        if (!current.isNullOrBlank()) return current
        val created = fallbackGenerator()
        context.dataStore.edit { it[KEY_DEVICE_ID] = created }
        return created
    }

    suspend fun setActiveLicense(hash: String?, checkTimeMs: Long) {
        context.dataStore.edit { prefs ->
            if (hash == null) prefs.remove(KEY_ACTIVE_LICENSE_HASH)
            else prefs[KEY_ACTIVE_LICENSE_HASH] = hash
            prefs[KEY_LAST_LICENSE_CHECK_MS] = checkTimeMs
        }
    }

    suspend fun setBackendConnection(url: String, jwt: String = "", refresh: String = "") {
        context.dataStore.edit { prefs ->
            prefs[KEY_BACKEND_URL] = url.trim().trimEnd('/')
            if (jwt.isNotBlank()) prefs[KEY_JWT_TOKEN] = jwt
            if (refresh.isNotBlank()) prefs[KEY_REFRESH_TOKEN] = refresh
        }
    }

    suspend fun setWhatsAppNumber(number: String) {
        context.dataStore.edit { it[KEY_USER_WHATSAPP] = number.trim() }
    }

    suspend fun setApiCredentials(openAiKey: String, finnhubKey: String, waToken: String, waPhoneId: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_OPENAI_KEY] = openAiKey.trim()
            prefs[KEY_FINNHUB_KEY] = finnhubKey.trim()
            prefs[KEY_WA_TOKEN] = waToken.trim()
            prefs[KEY_WA_PHONE_ID] = waPhoneId.trim()
        }
    }

    suspend fun setRobotPaused(paused: Boolean) {
        context.dataStore.edit { it[KEY_ROBOT_PAUSED] = paused }
    }

    suspend fun setTradingMode(mode: String) {
        context.dataStore.edit { it[KEY_TRADING_MODE] = mode }
    }

    suspend fun getSnapshot(): PrefsSnapshot {
        val prefs = context.dataStore.data.first()
        return PrefsSnapshot(
            activeLicenseHash = prefs[KEY_ACTIVE_LICENSE_HASH],
            lastLicenseCheckMs = prefs[KEY_LAST_LICENSE_CHECK_MS] ?: 0L,
            deviceId = prefs[KEY_DEVICE_ID] ?: "",
            backendUrl = prefs[KEY_BACKEND_URL] ?: "",
            jwtToken = prefs[KEY_JWT_TOKEN] ?: "",
            userWhatsApp = prefs[KEY_USER_WHATSAPP] ?: "+233 54 587 7775",
            openAiKey = prefs[KEY_OPENAI_KEY] ?: "",
            finnhubKey = prefs[KEY_FINNHUB_KEY] ?: "",
            waToken = prefs[KEY_WA_TOKEN] ?: "",
            waPhoneId = prefs[KEY_WA_PHONE_ID] ?: "",
            robotPaused = prefs[KEY_ROBOT_PAUSED] ?: false,
            tradingMode = prefs[KEY_TRADING_MODE] ?: "PAPER"
        )
    }
}

data class PrefsSnapshot(
    val activeLicenseHash: String?,
    val lastLicenseCheckMs: Long,
    val deviceId: String,
    val backendUrl: String,
    val jwtToken: String,
    val userWhatsApp: String,
    val openAiKey: String,
    val finnhubKey: String,
    val waToken: String,
    val waPhoneId: String,
    val robotPaused: Boolean,
    val tradingMode: String
)
