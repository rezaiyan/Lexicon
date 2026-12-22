package data.settings.remote

import kotlinx.serialization.Serializable

@Serializable
data class SettingsSyncDto(
    val languageCode: String,
    val themeMode: String,
    val notificationsEnabled: Boolean,
    val dailyReminderTime: String,
    val reviewRemindersEnabled: Boolean,
    /** Null keeps what the server has: another device may have picked a time. */
    val reminderTimeChosen: Boolean? = null,
)

@Serializable
data class TimezoneSyncDto(val timezone: String)
