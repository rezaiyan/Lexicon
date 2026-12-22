package domain.settings.usecase

import core.common.NoParamFlowUseCase
import core.common.NoParamUseCase
import core.common.Try
import core.common.UseCase
import domain.settings.repository.ISettingsRepository
import kotlinx.coroutines.flow.Flow

/** The hour picked for reminders; null while the server learns the best one. */
class ObserveReminderHourUseCase(private val settingsRepository: ISettingsRepository) : NoParamFlowUseCase<Int?> {
    override fun invoke(params: Unit): Flow<Int?> = settingsRepository.observeReminderHour()
}

/** Picks the local hour reminders arrive at; null hands the choice back to the server. */
class SetReminderHourUseCase(private val settingsRepository: ISettingsRepository) : UseCase<Int?, Unit> {
    override suspend fun invoke(params: Int?): Try<Unit> = settingsRepository.setReminderHour(params)
}

class RefreshReminderHourUseCase(private val settingsRepository: ISettingsRepository) : NoParamUseCase<Unit> {
    override suspend fun invoke(params: Unit): Try<Unit> = settingsRepository.refreshReminderHour()
}
