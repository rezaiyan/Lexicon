package fakes

import core.common.Try
import domain.settings.model.ThemeMode
import domain.settings.repository.ISettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

class FakeSettingsRepository : ISettingsRepository {
    var themeMode: ThemeMode = ThemeMode.AUTO
    var notificationsEnabled = true
    var reviewRemindersEnabled = true
    var failSetReviewReminders = false
    var motivationalMessagesEnabled = true
    val reminderHour = MutableStateFlow<Int?>(null)
    var minimumDueCards = 5
    var clearSettingsCalled = false

    override fun getThemeMode(): Flow<ThemeMode> = flowOf(themeMode)
    override suspend fun setThemeMode(mode: ThemeMode): Try<Unit> { themeMode = mode; return Try.success(Unit) }
    override suspend fun clearSettings(): Try<Unit> { clearSettingsCalled = true; return Try.success(Unit) }
    override fun getNotificationsEnabled(): Flow<Boolean> = flowOf(notificationsEnabled)
    override suspend fun setNotificationsEnabled(enabled: Boolean): Try<Unit> {
        notificationsEnabled = enabled
        return Try.success(Unit)
    }
    override fun getReviewRemindersEnabled(): Flow<Boolean> = flowOf(reviewRemindersEnabled)
    override suspend fun setReviewRemindersEnabled(enabled: Boolean): Try<Unit> {
        if (failSetReviewReminders) return Try.failure(RuntimeException("forced failure"))
        reviewRemindersEnabled = enabled
        return Try.success(Unit)
    }
    override fun getMotivationalMessagesEnabled(): Flow<Boolean> = flowOf(motivationalMessagesEnabled)
    override suspend fun setMotivationalMessagesEnabled(enabled: Boolean): Try<Unit> {
        motivationalMessagesEnabled = enabled
        return Try.success(Unit)
    }
    override fun observeReminderHour(): Flow<Int?> = reminderHour
    override suspend fun setReminderHour(hour: Int?): Try<Unit> {
        reminderHour.value = hour
        return Try.success(Unit)
    }
    val wordRushUntimed = MutableStateFlow(false)
    override fun observeWordRushUntimed(): Flow<Boolean> = wordRushUntimed
    override suspend fun setWordRushUntimed(untimed: Boolean): Try<Unit> {
        wordRushUntimed.value = untimed
        return Try.success(Unit)
    }
    override suspend fun getMinimumDueCards(): Try<Int> = Try.success(minimumDueCards)
    var dailyGoalWords = 10
    override suspend fun getDailyGoalWords(): Try<Int> = Try.success(dailyGoalWords)
    override suspend fun setDailyGoalWords(count: Int): Try<Unit> { dailyGoalWords = count; return Try.success(Unit) }
    override suspend fun setMinimumDueCards(count: Int): Try<Unit> { minimumDueCards = count; return Try.success(Unit) }

    var timezoneSyncCount = 0

    override suspend fun syncDeviceTimezone(): Try<Unit> {
        timezoneSyncCount++
        return Try.success(Unit)
    }
}
