package com.registry.mail.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Settings(
    val appName: String = "Outlook mail",
    val logoPath: String = "",
    val pinSet: Boolean = false,
    val biometric: Boolean = false,
    val autoLockMinutes: Int = 5,
    val remindersEnabled: Boolean = true,
    val backupReminderDays: Int = 7,
    val lastBackupAt: Long = 0L,
    val defaultFormat: String = "PDF",
    val darkTheme: Boolean = false,
    val seeded: Boolean = false
)

class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<Settings> = _state.asStateFlow()

    val current: Settings get() = _state.value

    private fun load(): Settings = Settings(
        appName = sp.getString("appName", null) ?: "Outlook mail",
        logoPath = sp.getString("logoPath", "") ?: "",
        pinSet = sp.getString("pinHash", null) != null,
        biometric = sp.getBoolean("biometric", false),
        autoLockMinutes = sp.getInt("autoLock", 5),
        remindersEnabled = sp.getBoolean("reminders", true),
        backupReminderDays = sp.getInt("backupDays", 7),
        lastBackupAt = sp.getLong("lastBackup", 0L),
        defaultFormat = sp.getString("defaultFormat", "PDF") ?: "PDF",
        darkTheme = sp.getBoolean("darkTheme", false),
        seeded = sp.getBoolean("seeded", false)
    )

    fun setAppName(v: String) = put { sp.edit().putString("appName", v).apply() }
    fun setLogoPath(v: String) = put { sp.edit().putString("logoPath", v).apply() }
    fun setBiometric(v: Boolean) = put { sp.edit().putBoolean("biometric", v).apply() }
    fun setAutoLock(v: Int) = put { sp.edit().putInt("autoLock", v).apply() }
    fun setReminders(v: Boolean) = put { sp.edit().putBoolean("reminders", v).apply() }
    fun setBackupDays(v: Int) = put { sp.edit().putInt("backupDays", v).apply() }
    fun setLastBackup(v: Long) = put { sp.edit().putLong("lastBackup", v).apply() }
    fun setDefaultFormat(v: String) = put { sp.edit().putString("defaultFormat", v).apply() }
    fun setDarkTheme(v: Boolean) = put { sp.edit().putBoolean("darkTheme", v).apply() }
    fun setSeeded(v: Boolean) = put { sp.edit().putBoolean("seeded", v).apply() }

    fun pinHash(): String? = sp.getString("pinHash", null)
    fun pinSalt(): String? = sp.getString("pinSalt", null)
    fun savePin(hash: String, salt: String) = put {
        sp.edit().putString("pinHash", hash).putString("pinSalt", salt).apply()
    }
    fun clearPin() = put { sp.edit().remove("pinHash").remove("pinSalt").apply() }

    private fun put(block: () -> Unit) {
        block()
        _state.value = load()
    }
}
