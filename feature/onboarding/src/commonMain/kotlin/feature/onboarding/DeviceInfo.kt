package feature.onboarding

/** What the first run asks the device about itself. */
class DeviceInfo(
    /** Two-letter code of the device's language; null when unknown. */
    val languageCode: () -> String?,
    /** False on the web, where reminders can't be delivered. */
    val hasReminders: Boolean,
)
