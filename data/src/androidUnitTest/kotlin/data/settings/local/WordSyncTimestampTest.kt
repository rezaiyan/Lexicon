package data.settings.local

import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import data.core.database.LexiconDatabase
import data.core.database.SettingsEntityData
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

/** The word sync time against a real SQLite schema. */
class WordSyncTimestampTest {

    private lateinit var driver: JdbcSqliteDriver
    private lateinit var settings: SettingsLocalDataSourceImpl

    @BeforeTest
    fun setUp() {
        driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        LexiconDatabase.Schema.synchronous().create(driver)
        settings = SettingsLocalDataSourceImpl(LexiconDatabase(driver).lexiconQueries)
    }

    @AfterTest
    fun tearDown() {
        driver.close()
    }

    @Test
    fun `sync time is kept when no setting was ever saved`() = runTest {
        settings.setWordSyncTimestamp(42L)

        assertEquals(42L, settings.getWordSyncTimestamp())
        assertEquals(SettingsEntityData(), settings.getSettings())
    }

    @Test
    fun `saving a setting keeps the sync time`() = runTest {
        settings.setWordSyncTimestamp(42L)

        settings.saveSettings(SettingsEntityData(dailyGoalWords = 20))

        assertEquals(42L, settings.getWordSyncTimestamp())
    }

    @Test
    fun `clearing the settings forgets the sync time`() = runTest {
        settings.setWordSyncTimestamp(42L)

        settings.clearSettings()

        assertEquals(0L, settings.getWordSyncTimestamp())
    }
}
