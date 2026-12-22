package domain.settings.repository

import core.common.Try
import domain.settings.model.ThemeMode
import domain.tts.model.TtsSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Domain layer repository interface for settings
 */
interface ISettingsRepository {
    fun getThemeMode(): Flow<ThemeMode>
    suspend fun setThemeMode(mode: ThemeMode): Try<Unit>
    suspend fun clearSettings(): Try<Unit>

    // Notification settings
    fun getNotificationsEnabled(): Flow<Boolean>
    suspend fun setNotificationsEnabled(enabled: Boolean): Try<Unit>
    fun getReviewRemindersEnabled(): Flow<Boolean>
    suspend fun setReviewRemindersEnabled(enabled: Boolean): Try<Unit>
    fun getMotivationalMessagesEnabled(): Flow<Boolean>
    suspend fun setMotivationalMessagesEnabled(enabled: Boolean): Try<Unit>

    /** Local hour (0-23) the learner picked for reminders; null while the server learns the best one. */
    fun observeReminderHour(): Flow<Int?> = flowOf(null)
    suspend fun setReminderHour(hour: Int?): Try<Unit> = Try.success(Unit)

    /** Lines the hour up with the server: one picked on another device comes in, an unsent one goes out. */
    suspend fun refreshReminderHour(): Try<Unit> = Try.success(Unit)

    suspend fun getMinimumDueCards(): Try<Int>
    suspend fun setMinimumDueCards(count: Int): Try<Unit>

    // Review tag selector preference
    fun getSkipTagSelector(): Flow<Boolean> = flowOf(false)
    suspend fun setSkipTagSelector(skip: Boolean): Try<Unit> = Try.success(Unit)

    /** Word Rush without the timer. */
    fun observeWordRushUntimed(): Flow<Boolean> = flowOf(false)
    suspend fun setWordRushUntimed(untimed: Boolean): Try<Unit> = Try.success(Unit)

    // TTS settings — default implementations keep existing fakes compiling
    fun getTtsSettings(): Flow<TtsSettings> = flowOf(TtsSettings())
    suspend fun setTtsSpeechRate(rate: Float): Try<Unit> = Try.success(Unit)
    suspend fun setTtsExpressiveness(value: Float): Try<Unit> = Try.success(Unit)

    // Per-language voice preference
    fun getTtsVoiceForLanguage(languageCode: String): Flow<Int> = flowOf(TtsSettings.DEFAULT_SPEAKER_ID)
    suspend fun setTtsVoiceForLanguage(languageCode: String, speakerId: Int): Try<Unit> = Try.success(Unit)

    // Per-language voice model choice; null means the language's default voice
    fun getTtsVoiceIdForLanguage(languageCode: String): Flow<String?> = flowOf(null)
    suspend fun setTtsVoiceIdForLanguage(languageCode: String, voiceId: String): Try<Unit> = Try.success(Unit)

    // Cached speaker count per language (persisted after first model load)
    fun getNumSpeakersForLanguage(languageCode: String): Flow<Int> = flowOf(1)
    suspend fun cacheNumSpeakersForLanguage(languageCode: String, numSpeakers: Int): Try<Unit> = Try.success(Unit)

    // Daily goal — default implementations keep existing fakes compiling
    /** Reports the device timezone to the server when it changed since the last report. */
    suspend fun syncDeviceTimezone(): Try<Unit> = Try.success(Unit)

    suspend fun getDailyGoalWords(): Try<Int> = Try.success(10)

    /** The daily goal as it changes; it is also the pace new words start at. */
    fun observeDailyGoalWords(): Flow<Int> = flowOf(10)
    suspend fun setDailyGoalWords(count: Int): Try<Unit> = Try.success(Unit)
}

