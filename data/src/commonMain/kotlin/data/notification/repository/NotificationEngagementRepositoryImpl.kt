package data.notification.repository

import app.cash.sqldelight.async.coroutines.awaitAsList
import core.common.Try
import core.common.exceptionOrNull
import core.error.DomainError
import data.core.database.LexiconQueries
import data.core.error.toDomainError
import data.notification.remote.IPushNotificationDataSource
import domain.notifications.repository.INotificationEngagementRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class NotificationEngagementRepositoryImpl(
    private val pushNotificationDataSource: IPushNotificationDataSource,
    private val queries: LexiconQueries,
) : INotificationEngagementRepository {

    // A tap also resumes the app, so both would send the same ids at once
    private val sending = Mutex()

    /** Queued before it is sent: offline or with the server down, [sendPendingOpens] delivers it later. */
    override suspend fun reportOpened(notificationLogId: Long): Try<Unit> = Try {
        queries.enqueueNotificationOpen(notificationLogId)
        sendQueue()
    }

    override suspend fun sendPendingOpens(): Try<Unit> = Try { sendQueue() }

    private suspend fun sendQueue() = sending.withLock {
        queries.getNotificationOpenQueue().awaitAsList().forEach { logId ->
            val result = pushNotificationDataSource.reportNotificationOpened(logId)
            if (result.isSuccess || result.exceptionOrNull().isRefusal()) queries.removeNotificationOpen(logId)
        }
    }

    /** The server answered and will never take this id, e.g. a push to another account. */
    private fun Throwable?.isRefusal(): Boolean =
        (this?.toDomainError() as? DomainError.Network.ServerError)?.code in 400..499

    override suspend fun reportRescueCompleted(rescueId: Long): Try<Unit> =
        pushNotificationDataSource.reportRescueCompleted(rescueId)
}
