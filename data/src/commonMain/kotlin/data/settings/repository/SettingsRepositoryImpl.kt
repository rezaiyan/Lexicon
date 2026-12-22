package data.settings.repository

import core.common.Try
import core.common.getOrThrow
import core.common.onSuccess
import data.core.database.SettingsEntityData
import data.settings.local.ISettingsLocalDataSource
import data.settings.remote.ISettingsRemoteDataSource
import data.settings.remote.SettingsSyncDto
import domain.settings.model.ThemeMode
import domain.settings.repository.ISettingsRepository
import domain.tts.model.TtsSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import utils.appLanguageTag

class SettingsRepositoryImpl(
    private val localDataSource: ISettingsLocalDataSource,
    private val remoteDataSource: ISettingsRemoteDataSource,
    private val scope: CoroutineScope,
    private val deviceTimezone: () -> String = { TimeZone.currentSystemDefault().id },
) : ISettingsRepository {

    /** Last zone the server accepted in this process; resumes in the same zone send nothing. */
    private var syncedTimezone: String? = null

    override fun getThemeMode(): Flow<ThemeMode> {
        return localDataSource.observeSettings()
            .map { settings -> ThemeMode.fromString(settings?.themeMode ?: ThemeMode.AUTO.name) }
    }

    override suspend fun setThemeMode(mode: ThemeMode): Try<Unit> = Try {
        val current = localDataSource.getSettings() ?: SettingsEntityData()
        val updated = current.copy(themeMode = mode.name)
        localDataSource.saveSettings(updated)
    }

    override fun getNotificationsEnabled(): Flow<Boolean> {
        return localDataSource.observeSettings().map { it?.notificationsEnabled ?: true }
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean): Try<Unit> {
        return Try {
            val current = localDataSource.getSettings() ?: SettingsEntityData()
            val updated = current.copy(notificationsEnabled = enabled)
            localDataSource.saveSettings(updated)
            scope.launch { remoteDataSource.syncSettings(updated.toSyncDto()) }
        }
    }

    override fun getReviewRemindersEnabled(): Flow<Boolean> {
        return localDataSource.observeSettings().map { it?.reviewReminders ?: true }
    }

    override suspend fun setReviewRemindersEnabled(enabled: Boolean): Try<Unit> = Try {
        val current = localDataSource.getSettings() ?: SettingsEntityData()
        val updated = current.copy(reviewReminders = enabled)
        localDataSource.saveSettings(updated)
        scope.launch { remoteDataSource.syncSettings(updated.toSyncDto()) }
    }

    override fun getMotivationalMessagesEnabled(): Flow<Boolean> {
        return localDataSource.observeSettings().map { it?.motivationalMessages ?: true }
    }

    override suspend fun setMotivationalMessagesEnabled(enabled: Boolean): Try<Unit> = Try {
        val current = localDataSource.getSettings() ?: SettingsEntityData()
        val updated = current.copy(motivationalMessages = enabled)
        localDataSource.saveSettings(updated)
    }

    override fun observeReminderHour(): Flow<Int?> =
        localDataSource.observeSettings().map { it?.pickedReminderHour }.distinctUntilChanged()

    override suspend fun setReminderHour(hour: Int?): Try<Unit> = Try {
        val updated = (localDataSource.getSettings() ?: SettingsEntityData()).withReminderHour(hour)
        localDataSource.saveSettings(updated)
        scope.launch { pushReminderHour(updated) }
    }

    override suspend fun refreshReminderHour(): Try<Unit> = Try {
        val remote = remoteDataSource.getSettings().getOrThrow()
        val local = localDataSource.getSettings() ?: SettingsEntityData()
        val remoteHour = remote.dailyReminderTime.takeIf { remote.reminderTimeChosen == true }?.toHour()
        when {
            remoteHour == local.pickedReminderHour -> Unit
            // Picked here while offline, or by a request that got lost
            local.reminderTimeChosen -> pushReminderHour(local)
            else -> localDataSource.saveSettings(local.withReminderHour(remoteHour))
        }
    }

    private suspend fun pushReminderHour(settings: SettingsEntityData) =
        remoteDataSource.syncSettings(settings.toSyncDto().copy(reminderTimeChosen = settings.reminderTimeChosen))

    override suspend fun getMinimumDueCards(): Try<Int> = Try {
        localDataSource.getSettings()?.minimumDueCards ?: 5
    }

    override suspend fun setMinimumDueCards(count: Int): Try<Unit> = Try {
        val current = localDataSource.getSettings() ?: SettingsEntityData()
        val updated = current.copy(minimumDueCards = count)
        localDataSource.saveSettings(updated)
    }

    override fun getSkipTagSelector(): Flow<Boolean> =
        localDataSource.observeSettings().map { it?.skipTagSelector ?: false }

    override suspend fun setSkipTagSelector(skip: Boolean): Try<Unit> = Try {
        val current = localDataSource.getSettings() ?: SettingsEntityData()
        localDataSource.saveSettings(current.copy(skipTagSelector = skip))
    }

    override fun observeWordRushUntimed(): Flow<Boolean> =
        localDataSource.observeSettings().map { it?.wordRushUntimed ?: false }

    override suspend fun setWordRushUntimed(untimed: Boolean): Try<Unit> = Try {
        val current = localDataSource.getSettings() ?: SettingsEntityData()
        localDataSource.saveSettings(current.copy(wordRushUntimed = untimed))
    }

    override fun getTtsSettings(): Flow<TtsSettings> {
        return localDataSource.observeSettings().map { settings ->
            TtsSettings(
                speechRate = settings?.ttsSpeed ?: TtsSettings.DEFAULT_SPEECH_RATE,
                expressiveness = settings?.ttsExpressiveness ?: TtsSettings.DEFAULT_EXPRESSIVENESS,
            )
        }
    }

    override suspend fun setTtsSpeechRate(rate: Float): Try<Unit> = Try {
        val current = localDataSource.getSettings() ?: SettingsEntityData()
        localDataSource.saveSettings(current.copy(ttsSpeed = rate))
    }

    override suspend fun setTtsExpressiveness(value: Float): Try<Unit> = Try {
        val current = localDataSource.getSettings() ?: SettingsEntityData()
        localDataSource.saveSettings(current.copy(ttsExpressiveness = value))
    }

    override fun getTtsVoiceForLanguage(languageCode: String): Flow<Int> =
        localDataSource.observeVoicePreferences().map { prefs ->
            prefs[languageCode] ?: TtsSettings.DEFAULT_SPEAKER_ID
        }

    override suspend fun setTtsVoiceForLanguage(languageCode: String, speakerId: Int): Try<Unit> = Try {
        localDataSource.setVoiceForLanguage(languageCode, speakerId)
    }

    override fun getTtsVoiceIdForLanguage(languageCode: String): Flow<String?> =
        localDataSource.observeVoiceIds().map { ids -> ids[languageCode] }

    override suspend fun setTtsVoiceIdForLanguage(languageCode: String, voiceId: String): Try<Unit> = Try {
        localDataSource.setVoiceIdForLanguage(languageCode, voiceId)
    }

    override fun getNumSpeakersForLanguage(languageCode: String): Flow<Int> =
        localDataSource.getNumSpeakersForLanguage(languageCode)

    override suspend fun cacheNumSpeakersForLanguage(languageCode: String, numSpeakers: Int): Try<Unit> = Try {
        localDataSource.cacheNumSpeakersForLanguage(languageCode, numSpeakers)
    }

    override suspend fun getDailyGoalWords(): Try<Int> = Try {
        localDataSource.getSettings()?.dailyGoalWords ?: 10
    }

    override fun observeDailyGoalWords(): Flow<Int> =
        localDataSource.observeSettings().map { it?.dailyGoalWords ?: 10 }.distinctUntilChanged()

    override suspend fun setDailyGoalWords(count: Int): Try<Unit> = Try {
        val current = localDataSource.getSettings() ?: SettingsEntityData()
        localDataSource.saveSettings(current.copy(dailyGoalWords = count))
    }

    override suspend fun syncDeviceTimezone(): Try<Unit> {
        val timezone = deviceTimezone()
        if (timezone == syncedTimezone) return Try.success(Unit)
        return remoteDataSource.syncTimezone(timezone).onSuccess { syncedTimezone = timezone }
    }

    override suspend fun clearSettings(): Try<Unit> = Try {
        // A different account may sign in next; it must report its timezone too
        syncedTimezone = null
        localDataSource.clearSettings()
    }
}

private fun SettingsEntityData.toSyncDto() = SettingsSyncDto(
    languageCode = appLanguageTag().substringBefore("-"),
    themeMode = themeMode,
    notificationsEnabled = notificationsEnabled,
    dailyReminderTime = dailyReminderTime,
    reviewRemindersEnabled = reviewReminders,
    reminderTimeChosen = true.takeIf { reminderTimeChosen },
)

private val SettingsEntityData.pickedReminderHour: Int?
    get() = if (reminderTimeChosen) dailyReminderTime.toHour() else null

private fun SettingsEntityData.withReminderHour(hour: Int?) = copy(
    dailyReminderTime = hour?.let { "${it.toString().padStart(2, '0')}:00" } ?: dailyReminderTime,
    reminderTimeChosen = hour != null,
)

private fun String.toHour(): Int? = substringBefore(':').toIntOrNull()
