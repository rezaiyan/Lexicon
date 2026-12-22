package domain.wordrush.usecase

import core.common.NoParamFlowUseCase
import core.common.Try
import core.common.UseCase
import domain.settings.repository.ISettingsRepository
import kotlinx.coroutines.flow.Flow

/** Whether the learner plays Word Rush without the timer. */
class ObserveWordRushUntimedUseCase(private val settings: ISettingsRepository) : NoParamFlowUseCase<Boolean> {
    override fun invoke(params: Unit): Flow<Boolean> = settings.observeWordRushUntimed()
}

class SetWordRushUntimedUseCase(private val settings: ISettingsRepository) : UseCase<Boolean, Unit> {
    override suspend fun invoke(params: Boolean): Try<Unit> = settings.setWordRushUntimed(params)
}
