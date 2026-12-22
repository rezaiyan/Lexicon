package data.settings.repository

import core.common.Try
import core.common.getOrThrow
import data.core.database.SettingsEntityData
import data.settings.local.ISettingsLocalDataSource
import data.settings.remote.ISettingsRemoteDataSource
import data.settings.remote.SettingsSyncDto
import domain.settings.model.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

class SettingsRepositoryImplTest {

    private val localDataSource = FakeSettingsLocalDataSource()

    private fun createRepo(
        remote: ISettingsRemoteDataSource = FakeSettingsRemoteDataSource(),
        scope: CoroutineScope = CoroutineScope(UnconfinedTestDispatcher()),
        deviceTimezone: () -> String = { "Europe/Berlin" },
    ) = SettingsRepositoryImpl(localDataSource, remote, scope, deviceTimezone)

    // --- Device timezone ---

    @Test
    fun `syncDeviceTimezone reports the zone once while it is unchanged`() = runTest {
        val remote = FakeSettingsRemoteDataSource()
        val repo = createRepo(remote = remote)

        repo.syncDeviceTimezone()
        repo.syncDeviceTimezone()

        assertEquals(listOf("Europe/Berlin"), remote.syncedTimezones)
    }

    @Test
    fun `syncDeviceTimezone reports a new zone after the device moved`() = runTest {
        val remote = FakeSettingsRemoteDataSource()
        var zone = "Europe/Berlin"
        val repo = createRepo(remote = remote, deviceTimezone = { zone })

        repo.syncDeviceTimezone()
        zone = "Asia/Tokyo"
        repo.syncDeviceTimezone()

        assertEquals(listOf("Europe/Berlin", "Asia/Tokyo"), remote.syncedTimezones)
    }

    @Test
    fun `syncDeviceTimezone retries on the next call after a failure`() = runTest {
        val remote = FakeSettingsRemoteDataSource(shouldFail = true)
        val repo = createRepo(remote = remote)

        repo.syncDeviceTimezone()
        repo.syncDeviceTimezone()

        assertEquals(2, remote.syncedTimezones.size)
    }

    // --- Theme Mode ---

    @Test
    fun `getThemeMode returns AUTO when no settings exist`() = runTest {
        val repo = createRepo()

        val mode = repo.getThemeMode().first()

        assertEquals(ThemeMode.AUTO, mode)
    }

    @Test
    fun `getThemeMode returns stored theme mode`() = runTest {
        localDataSource.settings = SettingsEntityData(themeMode = "DARK")
        val repo = createRepo()

        val mode = repo.getThemeMode().first()

        assertEquals(ThemeMode.DARK, mode)
    }

    @Test
    fun `getThemeMode falls back to AUTO for unknown value`() = runTest {
        localDataSource.settings = SettingsEntityData(themeMode = "UNKNOWN")
        val repo = createRepo()

        val mode = repo.getThemeMode().first()

        assertEquals(ThemeMode.AUTO, mode)
    }

    @Test
    fun `setThemeMode saves theme mode name`() = runTest {
        val repo = createRepo()

        repo.setThemeMode(ThemeMode.LIGHT)

        assertEquals("LIGHT", localDataSource.settings?.themeMode)
    }

    // --- Notifications ---

    @Test
    fun `getNotificationsEnabled returns true when no settings exist`() = runTest {
        val repo = createRepo()

        val enabled = repo.getNotificationsEnabled().first()

        assertTrue(enabled)
    }

    @Test
    fun `getNotificationsEnabled returns stored value`() = runTest {
        localDataSource.settings = SettingsEntityData(notificationsEnabled = false)
        val repo = createRepo()

        val enabled = repo.getNotificationsEnabled().first()

        assertFalse(enabled)
    }

    @Test
    fun `setNotificationsEnabled saves value`() = runTest {
        val repo = createRepo()

        repo.setNotificationsEnabled(false)

        assertFalse(localDataSource.settings!!.notificationsEnabled)
    }

    // --- Review Reminders ---

    @Test
    fun `getReviewRemindersEnabled returns true when no settings exist`() = runTest {
        val repo = createRepo()

        val enabled = repo.getReviewRemindersEnabled().first()

        assertTrue(enabled)
    }

    @Test
    fun `setReviewRemindersEnabled saves value`() = runTest {
        val repo = createRepo()

        repo.setReviewRemindersEnabled(false)

        assertFalse(localDataSource.settings!!.reviewReminders)
    }

    // --- Motivational Messages ---

    @Test
    fun `getMotivationalMessagesEnabled returns true when no settings exist`() = runTest {
        val repo = createRepo()

        val enabled = repo.getMotivationalMessagesEnabled().first()

        assertTrue(enabled)
    }

    @Test
    fun `setMotivationalMessagesEnabled saves value`() = runTest {
        val repo = createRepo()

        repo.setMotivationalMessagesEnabled(false)

        assertFalse(localDataSource.settings!!.motivationalMessages)
    }

    // --- Reminder hour ---

    @Test
    fun `a picked reminder hour is stored and sent and automatic takes it back`() = runTest {
        val remote = FakeSettingsRemoteDataSource()
        val repo = createRepo(remote = remote)
        assertNull(repo.observeReminderHour().first())

        repo.setReminderHour(8)
        advanceUntilIdle()
        assertEquals(8, repo.observeReminderHour().first())
        assertEquals("08:00" to true, remote.lastSyncedDto?.let { it.dailyReminderTime to it.reminderTimeChosen })

        repo.setReminderHour(null)
        advanceUntilIdle()
        assertNull(repo.observeReminderHour().first())
        assertEquals(false, remote.lastSyncedDto?.reminderTimeChosen)
    }

    @Test
    fun `other settings leave a time picked on another device alone`() = runTest {
        val remote = FakeSettingsRemoteDataSource()
        createRepo(remote = remote).setReviewRemindersEnabled(false)
        advanceUntilIdle()

        assertNull(remote.lastSyncedDto?.reminderTimeChosen)
    }

    @Test
    fun `refresh brings in a time picked elsewhere and resends one the server missed`() = runTest {
        val remote = FakeSettingsRemoteDataSource()
        val repo = createRepo(remote = remote)

        remote.stored = remote.stored.copy(dailyReminderTime = "21:00", reminderTimeChosen = true)
        repo.refreshReminderHour()
        assertEquals(21, repo.observeReminderHour().first())
        assertNull(remote.lastSyncedDto)

        remote.stored = remote.stored.copy(reminderTimeChosen = false)
        repo.refreshReminderHour()
        assertEquals(21, repo.observeReminderHour().first())
        assertEquals("21:00", remote.lastSyncedDto?.dailyReminderTime)
    }

    // --- Minimum Due Cards ---

    @Test
    fun `getMinimumDueCards returns default when no settings exist`() = runTest {
        val repo = createRepo()

        val count = repo.getMinimumDueCards().getOrThrow()

        assertEquals(5, count)
    }

    @Test
    fun `getMinimumDueCards returns stored value`() = runTest {
        localDataSource.settings = SettingsEntityData(minimumDueCards = 10)
        val repo = createRepo()

        val count = repo.getMinimumDueCards().getOrThrow()

        assertEquals(10, count)
    }

    @Test
    fun `setMinimumDueCards saves value`() = runTest {
        val repo = createRepo()

        repo.setMinimumDueCards(15)

        assertEquals(15, localDataSource.settings?.minimumDueCards)
    }

    // --- Clear Settings ---

    @Test
    fun `clearSettings removes all settings`() = runTest {
        localDataSource.settings = SettingsEntityData(
            languageCode = "de",
            themeMode = "DARK",
            notificationsEnabled = false
        )
        val repo = createRepo()

        repo.clearSettings()

        assertNull(localDataSource.settings)
        assertTrue(localDataSource.clearCalled)
    }

    // --- Edge Cases ---

    @Test
    fun `multiple setters accumulate on same settings record`() = runTest {
        val repo = createRepo()

        repo.setThemeMode(ThemeMode.DARK)
        repo.setNotificationsEnabled(false)
        repo.setMinimumDueCards(20)

        val saved = localDataSource.settings
        assertEquals("DARK", saved?.themeMode)
        assertFalse(saved!!.notificationsEnabled)
        assertEquals(20, saved.minimumDueCards)
    }

    // --- Background Sync ---

    @Test
    fun `setReviewRemindersEnabled triggers background sync with correct dto`() = runTest {
        val remote = FakeSettingsRemoteDataSource()
        val repo = createRepo(remote = remote, scope = CoroutineScope(StandardTestDispatcher(testScheduler)))

        repo.setReviewRemindersEnabled(false)
        advanceUntilIdle()

        assertEquals(1, remote.syncCallCount)
        assertEquals(false, remote.lastSyncedDto?.reviewRemindersEnabled)
    }

    @Test
    fun `setNotificationsEnabled triggers background sync with correct dto`() = runTest {
        val remote = FakeSettingsRemoteDataSource()
        val repo = createRepo(remote = remote, scope = CoroutineScope(StandardTestDispatcher(testScheduler)))

        repo.setNotificationsEnabled(false)
        advanceUntilIdle()

        assertEquals(1, remote.syncCallCount)
        assertEquals(false, remote.lastSyncedDto?.notificationsEnabled)
    }

    @Test
    fun `setReviewRemindersEnabled local write succeeds even when sync fails`() = runTest {
        val remote = FakeSettingsRemoteDataSource(shouldFail = true)
        val repo = createRepo(remote = remote, scope = backgroundScope)

        val result = repo.setReviewRemindersEnabled(true)
        advanceUntilIdle()

        assertTrue(result.isSuccess)
    }

    // --- Fakes ---

    private class FakeSettingsLocalDataSource : ISettingsLocalDataSource {
        var settings: SettingsEntityData? = null
        var clearCalled = false

        private val settingsFlow = MutableStateFlow<SettingsEntityData?>(null)

        override fun observeSettings(): Flow<SettingsEntityData?> {
            settingsFlow.value = settings
            return settingsFlow
        }

        override suspend fun getSettings(): SettingsEntityData? = settings

        override suspend fun saveSettings(data: SettingsEntityData) {
            settings = data
            settingsFlow.value = data
        }

        override suspend fun clearSettings() {
            settings = null
            settingsFlow.value = null
            clearCalled = true
        }
    }

    private class FakeSettingsRemoteDataSource(
        private val shouldFail: Boolean = false,
    ) : ISettingsRemoteDataSource {
        var syncCallCount = 0
        var lastSyncedDto: SettingsSyncDto? = null
        var stored = SettingsSyncDto("en", "AUTO", true, "18:00", true, reminderTimeChosen = false)

        override suspend fun getSettings(): Try<SettingsSyncDto> = Try.success(stored)

        override suspend fun syncSettings(settings: SettingsSyncDto): Try<Unit> {
            syncCallCount++
            lastSyncedDto = settings
            return if (shouldFail) Try { error("sync failed") } else Try.Success(Unit)
        }

        val syncedTimezones = mutableListOf<String>()

        override suspend fun syncTimezone(timezone: String): Try<Unit> {
            syncedTimezones += timezone
            return if (shouldFail) Try { error("sync failed") } else Try.Success(Unit)
        }
    }
}
