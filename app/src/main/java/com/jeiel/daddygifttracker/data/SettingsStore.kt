package com.jeiel.daddygifttracker.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val appLock: Boolean = false,
    val notifyDayBefore: Boolean = true,
    val notifySameDay: Boolean = true,
    val notifyBirthday: Boolean = true,
    val myName: String = "",
    val myGroup: String = "",
    /** 자동 백업이 쓰는 파일. 비어 있으면 자동 백업을 하지 않는다. */
    val backupUri: String = "",
    val backupName: String = "",
    val lastBackupAt: Long = 0,
    val backupError: String = "",
    /** 장부를 마지막으로 바꾼 때. [lastBackupAt]보다 뒤면 백업할 것이 있다. */
    val lastChangeAt: Long = 0,
) {
    val needsBackup: Boolean get() = lastChangeAt > lastBackupAt
}

class SettingsStore private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val flow = MutableStateFlow(read())
    val settings: StateFlow<Settings> = flow

    @Synchronized
    fun update(change: (Settings) -> Settings) {
        val next = change(flow.value)
        prefs.edit {
            putString("theme", next.theme.name)
            putBoolean("appLock", next.appLock)
            putBoolean("notifyDayBefore", next.notifyDayBefore)
            putBoolean("notifySameDay", next.notifySameDay)
            putBoolean("notifyBirthday", next.notifyBirthday)
            putString("myName", next.myName)
            putString("myGroup", next.myGroup)
            putString("backupUri", next.backupUri)
            putString("backupName", next.backupName)
            putLong("lastBackupAt", next.lastBackupAt)
            putString("backupError", next.backupError)
            putLong("lastChangeAt", next.lastChangeAt)
        }
        flow.value = next
    }

    private fun read() = Settings(
        theme = ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: ThemeMode.SYSTEM,
        appLock = prefs.getBoolean("appLock", false),
        notifyDayBefore = prefs.getBoolean("notifyDayBefore", true),
        notifySameDay = prefs.getBoolean("notifySameDay", true),
        notifyBirthday = prefs.getBoolean("notifyBirthday", true),
        myName = prefs.getString("myName", "").orEmpty(),
        myGroup = prefs.getString("myGroup", "").orEmpty(),
        backupUri = prefs.getString("backupUri", "").orEmpty(),
        backupName = prefs.getString("backupName", "").orEmpty(),
        lastBackupAt = prefs.getLong("lastBackupAt", 0),
        backupError = prefs.getString("backupError", "").orEmpty(),
        lastChangeAt = prefs.getLong("lastChangeAt", 0),
    )

    companion object {
        @Volatile
        private var instance: SettingsStore? = null

        fun get(context: Context): SettingsStore = instance ?: synchronized(this) {
            instance ?: SettingsStore(context.applicationContext).also { instance = it }
        }
    }
}
