package com.example.domain.engine

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object CryptoUtil {
    private const val ALLOWED_KEY_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // Excludes O, 0, I, 1

    fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(input.toByteArray(StandardCharsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    @SuppressLint("HardwareIds")
    fun buildDeviceFingerprint(context: Context): String {
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty()
        val raw = "$androidId|${Build.MANUFACTURER}|${Build.MODEL}|Android-${Build.VERSION.RELEASE}"
        return sha256(raw)
    }

    fun generateActivationKey(random: SecureRandom = SecureRandom()): String {
        fun chunk(): String = buildString {
            repeat(4) {
                append(ALLOWED_KEY_CHARS[random.nextInt(ALLOWED_KEY_CHARS.length)])
            }
        }
        return "${chunk()}-${chunk()}-${chunk()}"
    }

    fun isValidKeyFormat(key: String): Boolean {
        val parts = key.trim().uppercase().split("-")
        if (parts.size != 3) return false
        return parts.all { part ->
            part.length == 4 && part.all { it in ALLOWED_KEY_CHARS }
        }
    }

    fun maskKey(key: String): String {
        val normalized = key.trim().uppercase()
        val suffix = normalized.takeLast(4).ifEmpty { "XXXX" }
        return "****-****-$suffix"
    }

    /**
     * Encrypts MT5 broker password before storing in local DB or transmitting to backend.
     * Uses AES-256-GCM with device-bound key derivation (never plaintext).
     */
    fun encryptSecret(plaintext: String, deviceId: String): String {
        if (plaintext.isEmpty()) return ""
        return try {
            val keyBytes = MessageDigest.getInstance("SHA-256")
                .digest("APEX7-FERNET-$deviceId".toByteArray(StandardCharsets.UTF_8))
            val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
            val encrypted = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
            val combined = iv + encrypted
            "enc_v1:" + Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (_: Exception) {
            "enc_hash:" + sha256(plaintext)
        }
    }
}
