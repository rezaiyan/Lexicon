package data.notification.repository

import app.cash.sqldelight.async.coroutines.synchronous
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import core.common.Try
import data.core.database.LexiconDatabase
import data.core.network.error.NetworkException
import data.core.network.error.ServerException
import data.notification.remote.IPushNotificationDataSource
import data.notification.remote.model.RegisterPushTokenRequest
import data.settings.local.SettingsLocalDataSourceImpl
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** [NotificationEngagementRepositoryImpl] against a real SQLite schema. */
class NotificationEngagementRepositoryImplTest {

    private lateinit var driver: JdbcSqliteDriver
    private lateinit var settings: SettingsLocalDataSourceImpl
    private lateinit var repository: NotificationEngagementRepositoryImpl
    private val server = FakeServer()

    @BeforeTest
    fun setUp() {
        driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        LexiconDatabase.Schema.synchronous().create(driver)
        val queries = LexiconDatabase(driver).lexiconQueries
        settings = SettingsLocalDataSourceImpl(queries)
        repository = NotificationEngagementRepositoryImpl(server, queries)
    }

    @AfterTest
    fun tearDown() {
        driver.close()
    }

    @Test
    fun `a delivered tap is sent once`() = runTest {
        repository.reportOpened(1)
        repository.sendPendingOpens()

        assertEquals(listOf(1L), server.asked)
    }

    @Test
    fun `a tap made offline is sent later`() = runTest {
        server.failure = { NetworkException("offline") }
        repository.reportOpened(1)

        server.failure = { null }
        repository.sendPendingOpens()

        assertEquals(listOf(1L, 1L), server.asked)
    }

    @Test
    fun `a tap while the server restarts is sent with the next tap`() = runTest {
        server.failure = { ServerException("restarting", 502) }
        repository.reportOpened(1)

        server.failure = { null }
        server.asked.clear()
        repository.reportOpened(2)

        assertEquals(listOf(1L, 2L), server.asked)
    }

    @Test
    fun `a tap the server does not know is dropped and does not hold up others`() = runTest {
        server.failure = { id -> if (id == 1L) ServerException("not found", 404) else null }
        repository.reportOpened(1)
        repository.reportOpened(2)
        repository.sendPendingOpens()

        assertEquals(listOf(1L, 2L), server.asked)
    }

    @Test
    fun `signing out forgets unsent taps`() = runTest {
        server.failure = { NetworkException("offline") }
        repository.reportOpened(1)
        server.asked.clear()

        settings.clearSettings()
        repository.sendPendingOpens()

        assertEquals(emptyList(), server.asked)
    }

    private class FakeServer : IPushNotificationDataSource {
        val asked = mutableListOf<Long>()
        var failure: (Long) -> Throwable? = { null }

        override suspend fun reportNotificationOpened(notificationLogId: Long): Try<Unit> {
            asked += notificationLogId
            return failure(notificationLogId)?.let { Try.failure(it) } ?: Try.success(Unit)
        }

        override suspend fun registerPushToken(request: RegisterPushTokenRequest) = Try.success(Unit)
        override suspend fun deactivateAllTokens() = Try.success(Unit)
        override suspend fun deactivateToken(token: String) = Try.success(Unit)
        override suspend fun reportRescueCompleted(rescueId: Long) = Try.success(Unit)
    }
}
