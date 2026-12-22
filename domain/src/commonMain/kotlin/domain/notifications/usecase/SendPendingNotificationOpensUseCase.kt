package domain.notifications.usecase

import core.common.NoParamUseCase
import core.common.Try
import domain.notifications.repository.INotificationEngagementRepository

/** Sends the notification taps that did not reach the server when they happened. */
class SendPendingNotificationOpensUseCase(
    private val repository: INotificationEngagementRepository
) : NoParamUseCase<Unit> {

    override suspend fun invoke(params: Unit): Try<Unit> = repository.sendPendingOpens()
}
