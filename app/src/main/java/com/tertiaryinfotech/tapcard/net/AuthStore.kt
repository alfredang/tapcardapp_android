package com.tertiaryinfotech.tapcard.net

import android.content.Context

/** Persists the signed-in user's bearer token and identity in SharedPreferences. */
class AuthStore(context: Context) {

    private val prefs = context.getSharedPreferences("TapcardAuth", Context.MODE_PRIVATE)
    private val devicePrefs = context.getSharedPreferences("TapcardDevice", Context.MODE_PRIVATE)

    val token: String? get() = prefs.getString("token", null)
    val userName: String? get() = prefs.getString("name", null)
    val userEmail: String? get() = prefs.getString("email", null)

    fun save(token: String, name: String?, email: String?) {
        prefs.edit()
            .putString("token", token)
            .putString("name", name)
            .putString("email", email)
            .apply()
    }

    /** Whether the app locks behind fingerprint / face unlock (Settings → Security). */
    var biometricEnabled: Boolean
        get() = prefs.getBoolean("biometric", false)
        set(value) = prefs.edit().putBoolean("biometric", value).apply()

    /**
     * A contact that was being saved when the session expired, as JSON. Kept
     * across sign-in (and process death) so nothing scanned or typed is lost.
     */
    var pendingContact: String?
        get() = prefs.getString("pendingContact", null)
        set(value) = prefs.edit().apply {
            if (value == null) remove("pendingContact") else putString("pendingContact", value)
        }.apply()

    /**
     * Settings → Security → Stay signed in, in days (0 = every time); null when
     * never chosen. A device setting that outlives sign-out.
     */
    var sessionDays: Int?
        get() = if (devicePrefs.contains("sessionDays")) devicePrefs.getInt("sessionDays", 7) else null
        set(value) = devicePrefs.edit().apply {
            if (value == null) remove("sessionDays") else putInt("sessionDays", value)
        }.apply()

    /** When the user last signed in or unlocked (epoch ms); 0 = unknown. */
    var lastAuthAt: Long
        get() = prefs.getLong("lastAuthAt", 0L)
        set(value) = prefs.edit().putLong("lastAuthAt", value).apply()

    /** Drops only the token: the session ended but the identity is still shown on sign-in. */
    fun clearToken() = prefs.edit().remove("token").apply()

    fun clear() = prefs.edit().clear().apply()
}