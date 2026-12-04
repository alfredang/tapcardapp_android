package com.tertiaryinfotech.tapcard.util

import android.content.Context
import com.tertiaryinfotech.tapcard.model.UserSettings
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Local copy of the synced [UserSettings], so the QR and WhatsApp links use the
 * right country code offline and before the first server fetch completes.
 */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("TapcardSettings", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun load(): UserSettings =
        prefs.getString(KEY, null)
            ?.let { runCatching { json.decodeFromString<UserSettings>(it) }.getOrNull() }
            ?: UserSettings()

    fun save(settings: UserSettings) {
        prefs.edit().putString(KEY, json.encodeToString(settings)).apply()
    }

    /** The contact categories were changed offline and still have to be sent. */
    var contactTagsDirty: Boolean
        get() = prefs.getBoolean("contactTagsDirty", false)
        set(value) = prefs.edit().putBoolean("contactTagsDirty", value).apply()

    // Per-device flags (card helpers that run once, or once a day).
    fun flag(key: String): Boolean = prefs.getBoolean("flag.$key", false)
    fun setFlag(key: String) = prefs.edit().putBoolean("flag.$key", true).apply()
    fun time(key: String): Long = prefs.getLong("time.$key", 0L)
    fun setTime(key: String, value: Long) = prefs.edit().putLong("time.$key", value).apply()

    /** Sign-out: forget the account's synced settings and per-card flags. */
    fun clear() = prefs.edit().clear().apply()

    private companion object {
        const val KEY = "settings"
    }
}
