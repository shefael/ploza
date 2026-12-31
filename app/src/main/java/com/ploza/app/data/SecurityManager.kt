package com.ploza.app.data

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.util.Base64
import com.ploza.app.domain.AppLanguage
import com.ploza.app.domain.ThemeMode
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * F12 — Sécurité locale & Chiffrement de sauvegarde (.plz) :
 * - PIN obligatoire au premier lancement (4 à 6 chiffres), haché PBKDF2-HMAC-SHA256 + sel 32 octets.
 * - Biométrie native Android (API 28+ BiometricPrompt) en complément optionnel.
 * - Export / import manuel d'un vrai fichier chiffré AES-256-GCM (PBKDF2 100 000 itérations).
 */
interface SecurityPreferences {
    fun isOnboardingDone(): Boolean
    fun setOnboardingDone(done: Boolean)
    fun hasPin(): Boolean
    fun savePin(pin: String): Boolean
    fun verifyPin(pin: String): Boolean
    fun isBiometricEnabled(): Boolean
    fun setBiometricEnabled(enabled: Boolean)
    fun getAutoLockMinutes(): Int
    fun setAutoLockMinutes(minutes: Int)
    fun getLanguage(): AppLanguage
    fun setLanguage(lang: AppLanguage)
    fun getThemeMode(): ThemeMode
    fun setThemeMode(mode: ThemeMode)
    fun isIndicativeRateEnabled(): Boolean
    fun setIndicativeRateEnabled(enabled: Boolean)
    fun getIndicativeRateFcPerUsd(): Double
    fun setIndicativeRateFcPerUsd(rate: Double)
    fun isAdConsentGranted(): Boolean
    fun setAdConsentGranted(granted: Boolean)
    fun isAmountsMasked(): Boolean = false
    fun setAmountsMasked(masked: Boolean) {}
    fun isScreenPrivacyEnabled(): Boolean = false
    fun setScreenPrivacyEnabled(enabled: Boolean) {}
    fun getOrCreateRecoveryCode(): String = "PLZ-0000-0000"
    fun verifyRecoveryCode(code: String): Boolean = false
    fun getLastBackupEpochDay(): Long? = null
    fun setLastBackupEpochDay(epochDay: Long) {}
    fun resetAllSecurity() {}
    fun encryptBackupBytes(plainJson: String, password: String): ByteArray
    fun decryptBackupBytes(payloadBytes: ByteArray, password: String): String
}

class SecurityManager(context: Context) : SecurityPreferences {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val random = SecureRandom()

    override fun isOnboardingDone(): Boolean = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
    override fun setOnboardingDone(done: Boolean) = prefs.edit().putBoolean(KEY_ONBOARDING_DONE, done).apply()

    override fun hasPin(): Boolean = !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank()

    override fun savePin(pin: String): Boolean {
        if (pin.length !in 4..6 || !pin.all { it.isDigit() }) return false
        val salt = ByteArray(32).also { random.nextBytes(it) }
        val hash = BackupCryptoCodec.deriveKey(pin.toCharArray(), salt, PIN_ITERATIONS, 32)
        prefs.edit()
            .putString(KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_PIN_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
        return true
    }

    override fun verifyPin(pin: String): Boolean {
        if (pin.length !in 4..6 || !pin.all { it.isDigit() }) return false
        val saltB64 = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val hashB64 = prefs.getString(KEY_PIN_HASH, null) ?: return false
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val expected = Base64.decode(hashB64, Base64.NO_WRAP)
        val candidate = BackupCryptoCodec.deriveKey(pin.toCharArray(), salt, PIN_ITERATIONS, 32)
        return BackupCryptoCodec.constantTimeEquals(expected, candidate)
    }

    override fun isBiometricEnabled(): Boolean = prefs.getBoolean(KEY_BIOMETRIC, false)
    override fun setBiometricEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_BIOMETRIC, enabled).apply()

    override fun getAutoLockMinutes(): Int = prefs.getInt(KEY_AUTO_LOCK_MIN, 2)
    override fun setAutoLockMinutes(minutes: Int) = prefs.edit().putInt(KEY_AUTO_LOCK_MIN, minutes).apply()

    override fun getLanguage(): AppLanguage = AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, "fr") ?: "fr")
    override fun setLanguage(lang: AppLanguage) = prefs.edit().putString(KEY_LANGUAGE, lang.code).apply()

    override fun getThemeMode(): ThemeMode = ThemeMode.fromCode(prefs.getString(KEY_THEME_MODE, "light") ?: "light")
    override fun setThemeMode(mode: ThemeMode) = prefs.edit().putString(KEY_THEME_MODE, mode.code).apply()

    override fun isIndicativeRateEnabled(): Boolean = prefs.getBoolean(KEY_RATE_ENABLED, false)
    override fun setIndicativeRateEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_RATE_ENABLED, enabled).apply()

    override fun getIndicativeRateFcPerUsd(): Double =
        prefs.getString(KEY_RATE_VALUE, "2850")?.toDoubleOrNull() ?: 2850.0

    override fun setIndicativeRateFcPerUsd(rate: Double) =
        prefs.edit().putString(KEY_RATE_VALUE, rate.toString()).apply()

    override fun isAdConsentGranted(): Boolean = prefs.getBoolean(KEY_AD_CONSENT, false)
    override fun setAdConsentGranted(granted: Boolean) = prefs.edit().putBoolean(KEY_AD_CONSENT, granted).apply()

    override fun isAmountsMasked(): Boolean = prefs.getBoolean(KEY_AMOUNTS_MASKED, false)
    override fun setAmountsMasked(masked: Boolean) = prefs.edit().putBoolean(KEY_AMOUNTS_MASKED, masked).apply()

    override fun isScreenPrivacyEnabled(): Boolean = prefs.getBoolean(KEY_SCREEN_PRIVACY, false)
    override fun setScreenPrivacyEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_SCREEN_PRIVACY, enabled).apply()

    override fun getOrCreateRecoveryCode(): String {
        val existing = prefs.getString(KEY_RECOVERY_CODE, null)
        if (!existing.isNullOrBlank()) return existing
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        fun block(): String = (1..4).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
        val generated = "PLZ-${block()}-${block()}"
        prefs.edit().putString(KEY_RECOVERY_CODE, generated).apply()
        return generated
    }

    override fun verifyRecoveryCode(code: String): Boolean {
        val expected = prefs.getString(KEY_RECOVERY_CODE, null)?.trim()?.uppercase() ?: return false
        val candidate = code.trim().uppercase().replace(" ", "")
        return expected.isNotEmpty() && candidate == expected
    }

    override fun getLastBackupEpochDay(): Long? =
        if (prefs.contains(KEY_LAST_BACKUP_DAY)) prefs.getLong(KEY_LAST_BACKUP_DAY, 0L) else null

    override fun setLastBackupEpochDay(epochDay: Long) {
        prefs.edit().putLong(KEY_LAST_BACKUP_DAY, epochDay).apply()
    }

    override fun resetAllSecurity() {
        prefs.edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .remove(KEY_BIOMETRIC)
            .remove(KEY_ONBOARDING_DONE)
            .remove(KEY_RECOVERY_CODE)
            .apply()
    }

    override fun encryptBackupBytes(plainJson: String, password: String): ByteArray =
        BackupCryptoCodec.encrypt(plainJson, password)

    override fun decryptBackupBytes(payloadBytes: ByteArray, password: String): String =
        BackupCryptoCodec.decrypt(payloadBytes, password)

    companion object {
        private const val PREFS_NAME = "ploza_security_v2"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_BIOMETRIC = "biometric_enabled"
        private const val KEY_AUTO_LOCK_MIN = "auto_lock_min"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_RATE_ENABLED = "indicative_rate_enabled"
        private const val KEY_RATE_VALUE = "indicative_rate_fc_per_usd"
        private const val KEY_AD_CONSENT = "ad_consent"
        private const val KEY_AMOUNTS_MASKED = "amounts_masked"
        private const val KEY_SCREEN_PRIVACY = "screen_privacy_flag_secure"
        private const val KEY_RECOVERY_CODE = "recovery_code_v3"
        private const val KEY_LAST_BACKUP_DAY = "last_backup_epoch_day"
        private const val PIN_ITERATIONS = 24_000
    }
}

/**
 * Codec pur JVM (sans android.util.Base64) pour pouvoir être testé unitairement sur JVM.
 */
object BackupCryptoCodec {
    private const val BACKUP_MAGIC = "PLZ2"
    private const val BACKUP_ITERATIONS = 100_000
    private val random = SecureRandom()

    fun encrypt(plainJson: String, password: String): ByteArray {
        require(password.length >= 4) { "Mot de passe trop court (min 4 caractères)." }
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val keyBytes = deriveKey(password.toCharArray(), salt, BACKUP_ITERATIONS, 32)
        val secretKey = SecretKeySpec(keyBytes, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))
        val encoder = java.util.Base64.getEncoder()
        val formatted = listOf(
            BACKUP_MAGIC,
            encoder.encodeToString(salt),
            encoder.encodeToString(iv),
            encoder.encodeToString(encrypted)
        ).joinToString(":")
        return formatted.toByteArray(Charsets.UTF_8)
    }

    fun decrypt(payloadBytes: ByteArray, password: String): String {
        val text = String(payloadBytes, Charsets.UTF_8).trim()
        val parts = text.split(":")
        require(parts.size == 4 && (parts[0] == BACKUP_MAGIC || parts[0] == "PLZ1")) {
            "Format de fichier de sauvegarde PLŌZA (.plz) invalide."
        }
        val iterations = if (parts[0] == "PLZ1") 65_536 else BACKUP_ITERATIONS
        val decoder = java.util.Base64.getDecoder()
        val salt = decoder.decode(parts[1])
        val iv = decoder.decode(parts[2])
        val cipherBytes = decoder.decode(parts[3])
        val keyBytes = deriveKey(password.toCharArray(), salt, iterations, 32)
        val secretKey = SecretKeySpec(keyBytes, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        val plainBytes = cipher.doFinal(cipherBytes)
        return String(plainBytes, Charsets.UTF_8)
    }

    fun deriveKey(chars: CharArray, salt: ByteArray, iterations: Int, keyBytes: Int): ByteArray {
        val spec = PBEKeySpec(chars, salt, iterations, keyBytes * 8)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
        return diff == 0
    }
}

/**
 * Authentification biométrique native Android (API 28+ BiometricPrompt du SDK, 0 dépendance externe).
 */
object BiometricAuthHelper {

    fun isAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) ||
            context.packageManager.hasSystemFeature("android.hardware.biometrics.face")
    }

    fun prompt(
        activity: Activity,
        title: String,
        subtitle: String,
        cancelLabel: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onError("Biométrie disponible à partir d'Android 9.")
            return
        }
        try {
            val prompt = BiometricPrompt.Builder(activity)
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButton(cancelLabel, activity.mainExecutor) { _, _ -> }
                .build()

            prompt.authenticate(
                CancellationSignal(),
                activity.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                            errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                        ) {
                            errString?.toString()?.let(onError)
                        }
                    }
                }
            )
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Biométrie indisponible.")
        }
    }
}
