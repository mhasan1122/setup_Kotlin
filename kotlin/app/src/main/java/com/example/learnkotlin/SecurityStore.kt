package com.example.learnkotlin

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest

enum class AuthMethod {
    PIN,
    PATTERN
}

class SecurityStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("emerald_secure_prefs", Context.MODE_PRIVATE)

    var isProtectionEnabled: Boolean
        get() = prefs.getBoolean(KEY_PROTECTION_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_PROTECTION_ENABLED, value).apply()

    var isBiometricEnabled: Boolean
        get() = prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, value).apply()

    var preferredAuthMethod: AuthMethod
        get() = when (prefs.getString(KEY_AUTH_METHOD, AuthMethod.PIN.name)) {
            AuthMethod.PATTERN.name -> AuthMethod.PATTERN
            else -> AuthMethod.PIN
        }
        set(value) = prefs.edit().putString(KEY_AUTH_METHOD, value.name).apply()

    fun hasPin(): Boolean = !prefs.getString(KEY_PIN_HASH, null).isNullOrEmpty()

    fun hasPattern(): Boolean = !prefs.getString(KEY_PATTERN_HASH, null).isNullOrEmpty()

    fun hasAnyCredential(): Boolean = hasPin() || hasPattern()

    fun savePin(pin: String) {
        prefs.edit().putString(KEY_PIN_HASH, sha256(pin)).apply()
    }

    fun verifyPin(pin: String): Boolean {
        val saved = prefs.getString(KEY_PIN_HASH, null) ?: return false
        return saved == sha256(pin)
    }

    fun savePattern(pattern: List<Int>) {
        val encoded = pattern.joinToString("-")
        prefs.edit().putString(KEY_PATTERN_HASH, sha256(encoded)).apply()
    }

    fun verifyPattern(pattern: List<Int>): Boolean {
        val saved = prefs.getString(KEY_PATTERN_HASH, null) ?: return false
        return saved == sha256(pattern.joinToString("-"))
    }

    fun getLockedPackages(): Set<String> =
        prefs.getStringSet(KEY_LOCKED_PACKAGES, emptySet())?.toSet() ?: emptySet()

    fun setPackageLocked(packageName: String, locked: Boolean) {
        val current = getLockedPackages().toMutableSet()
        if (locked) current.add(packageName) else current.remove(packageName)
        prefs.edit().putStringSet(KEY_LOCKED_PACKAGES, current).apply()
    }

    fun isPackageLocked(packageName: String): Boolean =
        getLockedPackages().contains(packageName)

    fun markAppUnlocked(packageName: String) {
        prefs.edit()
            .putString(KEY_LAST_UNLOCKED_PKG, packageName)
            .putLong(KEY_LAST_UNLOCKED_AT, System.currentTimeMillis())
            .apply()
    }

    fun isTemporarilyUnlocked(packageName: String): Boolean {
        val lastPkg = prefs.getString(KEY_LAST_UNLOCKED_PKG, null) ?: return false
        val lastAt = prefs.getLong(KEY_LAST_UNLOCKED_AT, 0L)
        if (lastPkg != packageName) return false
        return (System.currentTimeMillis() - lastAt) < UNLOCK_GRACE_MS
    }

    fun clearTemporaryUnlock() {
        prefs.edit()
            .remove(KEY_LAST_UNLOCKED_PKG)
            .remove(KEY_LAST_UNLOCKED_AT)
            .apply()
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val KEY_PROTECTION_ENABLED = "protection_enabled"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_AUTH_METHOD = "auth_method"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_PATTERN_HASH = "pattern_hash"
        private const val KEY_LOCKED_PACKAGES = "locked_packages"
        private const val KEY_LAST_UNLOCKED_PKG = "last_unlocked_pkg"
        private const val KEY_LAST_UNLOCKED_AT = "last_unlocked_at"
        private const val UNLOCK_GRACE_MS = 15_000L
    }
}
